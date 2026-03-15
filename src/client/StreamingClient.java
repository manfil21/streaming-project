package client;

import common.SSLConfig;
import java.io.BufferedReader;
import java.util.logging.FileHandler;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import javax.net.ssl.SSLSocketFactory;


public class StreamingClient {

    private static final Logger logger = Logger.getLogger(StreamingClient.class.getName());

    
    private static final int ADAPTIVE_CHECK_INTERVAL_MS = 5000;

    private final String serverHost;
    private final int serverPort;
    private final boolean useSSL;
    private final ClientGUI gui;

    private final SpeedTestManager speedTest;
    private final MediaPlayer mediaPlayer;

    
    private Socket controlSocket;
    private BufferedReader serverIn;
    private PrintWriter serverOut;
    private boolean connected;

    
    private final Object socketLock = new Object();

    
    private volatile boolean stoppedByUser;
    private volatile boolean adaptiveMonitoring;
    private Thread adaptiveThread;
    private String currentResolution;

    
    private long sessionStartTime;
    private int videosPlayed;
    private int qualityChanges;

    public StreamingClient(String serverHost, int serverPort, boolean useSSL, ClientGUI gui) {
        this.serverHost = serverHost;
        this.serverPort = serverPort;
        this.useSSL = useSSL;
        this.gui = gui;
        this.speedTest = new SpeedTestManager();
        this.mediaPlayer = new MediaPlayer();

        this.connected = false;
        this.stoppedByUser = false;
        this.adaptiveMonitoring = false;
        this.videosPlayed = 0;
        this.qualityChanges = 0;

        setupLogging();
    }

    private void setupLogging() {
        if (logger.getHandlers().length > 0) {
            return;
        }

        try {
            FileHandler fh = new FileHandler("client.log", true);
            fh.setFormatter(new SimpleFormatter());
            logger.addHandler(fh);
            logger.setLevel(Level.ALL);
        } catch (IOException e) {
            System.err.println("Αποτυχία δημιουργίας client log: " + e.getMessage());
        }
    }

    
    public boolean runSpeedTest() {
        log("Εκτέλεση speed test (5 sec download test)...");
        speedTest.runSpeedTest();

        if (speedTest.hasSpeedMeasurement()) {
            log("Speed test αποτέλεσμα: "
                    + String.format("%.2f", speedTest.getDownloadSpeedKbps())
                    + " Kbps ("
                    + String.format("%.2f", speedTest.getDownloadSpeedMbps())
                    + " Mbps)");
            return true;
        }

        log("Το speed test απέτυχε: " + speedTest.getLastError());
        return false;
    }

    
    public void setManualSpeed(double speedKbps) {
        speedTest.setManualSpeed(speedKbps);
        log("Manual speed: " + speedKbps + " Kbps");
    }

    
    public List<String> requestVideoList(String format) {
        List<String> videos = new ArrayList<>();

        double bandwidth = speedTest.getDownloadSpeedKbps();
        if (!speedTest.hasSpeedMeasurement() || bandwidth <= 0) {
            log("Δεν υπάρχει έγκυρη μέτρηση bandwidth. Εκτελέστε speed test ή ορίστε manual speed.");
            return videos;
        }

        try {
            synchronized (socketLock) {
                
                closeConnectionInternal();

                if (useSSL) {
                    SSLSocketFactory sslFactory = SSLConfig.getClientSocketFactory();
                    if (sslFactory != null) {
                        controlSocket = sslFactory.createSocket(serverHost, serverPort);
                        log("SSL σύνδεση με server.");
                    } else {
                        controlSocket = new Socket(serverHost, serverPort);
                        log("SSL αποτυχία, fallback σε απλή σύνδεση.");
                    }
                } else {
                    controlSocket = new Socket(serverHost, serverPort);
                }
                serverIn = new BufferedReader(new InputStreamReader(controlSocket.getInputStream()));
                serverOut = new PrintWriter(controlSocket.getOutputStream(), true);
                connected = true;
                sessionStartTime = System.currentTimeMillis();
            }

            log("Σύνδεση με server: " + serverHost + ":" + serverPort);

            String request = bandwidth + "|" + format;
            synchronized (socketLock) {
                serverOut.println(request);

                String line;
                while ((line = serverIn.readLine()) != null) {
                    if ("END".equals(line)) {
                        break;
                    }
                    if (line.startsWith("ERROR")) {
                        log("Server σφάλμα: " + line);
                        closeConnection();
                        return videos;
                    }
                    videos.add(line);
                }
            }

            log("Λήφθηκαν " + videos.size() + " κατάλληλα βίντεο.");
        } catch (Exception e) {
            log("Σφάλμα σύνδεσης: " + e.getMessage());
            logger.severe("Connection error: " + e.getMessage());
            closeConnection();
        }

        return videos;
    }

    
    public boolean startStreaming(String fileName, String protocol, boolean record) {
        try {
            synchronized (socketLock) {
                if (!connected || controlSocket == null || controlSocket.isClosed()) {
                    log("Δεν υπάρχει ενεργή σύνδεση ελέγχου. Πατήστε «Λήψη Λίστας».");
                    if (gui != null) {
                        gui.onStreamingSessionEnded();
                    }
                    return false;
                }
            }

            stoppedByUser = false;
            adaptiveMonitoring = false;
            qualityChanges = 0;

            
            String[] nameParts = fileName.split("-");
            String resPart = nameParts[nameParts.length - 1];
            currentResolution = resPart.split("\\.")[0];

            String selection = fileName + "|" + protocol;
            synchronized (socketLock) {
                serverOut.println(selection);
            }
            log("Αποστολή επιλογής: file=" + fileName + ", protocol=" + protocol);

            String response;
            synchronized (socketLock) {
                response = serverIn.readLine();
            }

            if (response == null) {
                log("Η συνεδρία ελέγχου έληξε από τον server. Πατήστε «Λήψη Λίστας» για νέο βίντεο.");
                closeConnection();
                if (gui != null) {
                    gui.onStreamingSessionEnded();
                }
                return false;
            }

            if (response.startsWith("ERROR")) {
                log("Server σφάλμα: " + response);
                closeConnection();
                if (gui != null) {
                    gui.onStreamingSessionEnded();
                }
                return false;
            }

            String[] parts = response.split("\\|");
            if (parts.length < 2 || !"STREAMING".equals(parts[0])) {
                log("Μη αναμενόμενη απάντηση: " + response);
                closeConnection();
                if (gui != null) {
                    gui.onStreamingSessionEnded();
                }
                return false;
            }

            int streamPort = Integer.parseInt(parts[1]);
            log("Streaming port: " + streamPort);

            if (gui != null) {
                gui.updateStatus("Streaming: " + fileName + " [" + currentResolution + "]");
            }

            boolean playSuccess = mediaPlayer.startPlayback(protocol, streamPort, fileName);

            if (record && playSuccess) {
                String recordFile = "recorded_" + fileName;
                mediaPlayer.startRecording(protocol, streamPort, recordFile);
                log("Εγγραφή σε: " + recordFile);
            }

            if (playSuccess) {
                videosPlayed++;
                log("Αναπαραγωγή ξεκίνησε: " + fileName
                        + " [" + currentResolution + "] via " + protocol);

                startAdaptiveMonitoring();
                new Thread(this::monitorPlayback, "playback-monitor").start();
                return true;
            } else {
                log("Αποτυχία εκκίνησης player.");
                closeConnection();
                if (gui != null) {
                    gui.onStreamingSessionEnded();
                }
                return false;
            }

        } catch (Exception e) {
            log("Σφάλμα streaming: " + e.getMessage());
            logger.severe("Streaming error: " + e.getMessage());
            closeConnection();
            if (gui != null) {
                gui.onStreamingSessionEnded();
            }
            return false;
        }
    }

    
    private void monitorPlayback() {
        long playbackStart = System.currentTimeMillis();

        while (mediaPlayer.isPlaying()) {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                break;
            }
        }

        adaptiveMonitoring = false;
        long totalTime = (System.currentTimeMillis() - playbackStart) / 1000;

        log("Αναπαραγωγή ολοκληρώθηκε. Διάρκεια: " + totalTime
                + "s, Αλλαγές ποιότητας: " + qualityChanges);

        if (gui != null) {
            gui.updateBitrate("--");
        }

        if (!stoppedByUser) {
            sendStopToServer();
        } else if (gui != null) {
            gui.onStreamingSessionEnded();
        }
    }

    
    private void startAdaptiveMonitoring() {
        adaptiveMonitoring = true;

        adaptiveThread = new Thread(() -> {
            while (adaptiveMonitoring && mediaPlayer.isPlaying()) {
                try {
                    Thread.sleep(ADAPTIVE_CHECK_INTERVAL_MS);

                    if (!adaptiveMonitoring || stoppedByUser || !mediaPlayer.isPlaying()) {
                        break;
                    }

                    double estimatedBandwidth = estimateCurrentBandwidth();
                    if (gui != null) {
                        gui.updateBitrate(String.format("%.0f Kbps [%s]",
                                estimatedBandwidth, currentResolution));
                    }

                    
                    String optimalRes = common.ProtocolUtils.getMaxResolutionForBandwidth(
                            estimatedBandwidth);
                    if (optimalRes == null || optimalRes.equals(currentResolution)) {
                        continue; 
                    }

                    int optimalIdx = common.ProtocolUtils.getResolutionIndex(optimalRes);
                    int currentIdx = common.ProtocolUtils.getResolutionIndex(currentResolution);

                    String currentProto = mediaPlayer.getCurrentProtocol();
                    boolean isTcp = common.ProtocolUtils.PROTOCOL_TCP.equals(currentProto);

                    if (isTcp) {
                        
                        if (optimalIdx < currentIdx) {
                            log("Adaptive (TCP): bandwidth έπεσε -> "
                                    + currentResolution + " -> " + optimalRes);
                            requestAdaptiveChange(estimatedBandwidth);
                        }
                    } else {
                        
                        if (optimalIdx != currentIdx) {
                            log("Adaptive (UDP/RTP): " + currentResolution
                                    + " -> " + optimalRes);
                            requestAdaptiveChange(estimatedBandwidth);
                        }
                    }

                } catch (InterruptedException e) {
                    break;
                }
            }
        }, "adaptive-monitor");

        adaptiveThread.setDaemon(true);
        adaptiveThread.start();
    }

    
    private double estimateCurrentBandwidth() {
        double base = speedTest.getDownloadSpeedKbps();
        double variation = (Math.random() * 0.30) - 0.15; 
        double estimated = base * (1.0 + variation);
        return Math.max(100, estimated);
    }

    
    private void requestAdaptiveChange(double newBandwidthKbps) {
        try {
            synchronized (socketLock) {
                if (!connected || serverOut == null || serverIn == null) {
                    return;
                }

                serverOut.println("ADAPTIVE|" + newBandwidthKbps);
                String response = serverIn.readLine();

                if (response != null && response.startsWith("ADAPTIVE_RESULT|")) {
                    String[] parts = response.split("\\|");
                    if (parts.length >= 2) {
                        String status = parts[1];

                        if ("OK".equals(status) && parts.length >= 3) {
                            String oldRes = currentResolution;
                            currentResolution = parts[2];
                            qualityChanges++;
                            log("Adaptive αλλαγή ποιότητας: " + oldRes + " -> " + currentResolution);

                            if (gui != null) {
                                gui.updateStatus("Streaming [" + currentResolution + "] (adaptive)");
                            }
                        } else if ("SAME".equals(status)) {
                            
                        } else if ("ERROR".equals(status)) {
                            String errorMsg = parts.length >= 3 ? parts[2] : "unknown";
                            log("Adaptive απόρριψη: " + errorMsg);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log("Adaptive update απέτυχε: " + e.getMessage());
        }
    }

    
    private void sendStopToServer() {
        try {
            synchronized (socketLock) {
                if (serverOut != null && serverIn != null) {
                    serverOut.println("STOP");

                    String doneMsg = serverIn.readLine();
                    String statsMsg = serverIn.readLine();

                    if (doneMsg != null) {
                        log("Απάντηση server: " + doneMsg);
                    }

                    if (statsMsg != null && statsMsg.startsWith("STATS|")) {
                        log("Server stats: " + statsMsg);
                    }
                }
            }
        } catch (Exception e) {
            log("Η συνεδρία streaming έκλεισε: " + e.getMessage());
        } finally {
            closeConnection();
            log("Η συνεδρία ολοκληρώθηκε. Για νέο βίντεο πατήστε «Λήψη Λίστας».");
            if (gui != null) {
                gui.onStreamingSessionEnded();
            }
        }
    }

    
    public void stopStreaming() {
        stoppedByUser = true;
        adaptiveMonitoring = false;
        mediaPlayer.stopAll();

        sendStopToServer();
        log("Streaming σταμάτησε.");
    }

    
    public void disconnect() {
        adaptiveMonitoring = false;

        if (mediaPlayer.isPlaying()) {
            stopStreaming();
        } else {
            mediaPlayer.stopAll();
            closeConnection();
            log("Αποσυνδέθηκε.");
        }
    }

    
    private void closeConnection() {
        synchronized (socketLock) {
            closeConnectionInternal();
        }
    }

    
    private void closeConnectionInternal() {
        connected = false;

        try {
            if (serverIn != null) {
                serverIn.close();
            }
        } catch (IOException ignored) {
        }

        if (serverOut != null) {
            serverOut.close();
        }

        try {
            if (controlSocket != null && !controlSocket.isClosed()) {
                controlSocket.close();
            }
        } catch (IOException ignored) {
        }

        controlSocket = null;
        serverIn = null;
        serverOut = null;
    }

    
    private void log(String message) {
        logger.info(message);
        if (gui != null) {
            gui.appendLog(message);
        }
    }

    public double getDownloadSpeedKbps() {
        return speedTest.getDownloadSpeedKbps();
    }

    public boolean hasBandwidthEstimate() {
        return speedTest.hasSpeedMeasurement();
    }

    public boolean isUsingManualSpeed() {
        return speedTest.isManualOverride();
    }

    public String getLastSpeedTestError() {
        return speedTest.getLastError();
    }

    public int getVideosPlayed() {
        return videosPlayed;
    }

    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> {
            ClientGUI gui = new ClientGUI();
            gui.setVisible(true);
        });
    }
}
