package server;

import common.ProtocolUtils;
import common.SSLConfig;
import common.VideoFile;

import javax.net.ssl.SSLServerSocketFactory;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.*;


public class StreamingServer {
    private static final Logger logger = Logger.getLogger(StreamingServer.class.getName());

    private int port;
    private String videosDir;
    private boolean useSSL;
    private ServerGUI gui;

    private VideoManager videoManager;
    private ServerSocket serverSocket;
    private ExecutorService threadPool;
    private AtomicInteger clientCounter;
    private boolean running;

    
    private long startTime;
    private int totalConnections;

    public StreamingServer(int port, String videosDir, boolean useSSL, ServerGUI gui) {
        this.port = port;
        this.videosDir = videosDir;
        this.useSSL = useSSL;
        this.gui = gui;
        this.clientCounter = new AtomicInteger(0);
        this.totalConnections = 0;

        setupLogging();
    }

   
    private void setupLogging() {
        
        if (logger.getHandlers().length > 0) return;

        try {
            FileHandler fh = new FileHandler("server.log", true);
            fh.setFormatter(new SimpleFormatter());
            logger.addHandler(fh);
            logger.setLevel(Level.ALL);
        } catch (IOException e) {
            System.err.println("Αποτυχία δημιουργίας log αρχείου: " + e.getMessage());
        }
    }

    
    public void start() {
        startTime = System.currentTimeMillis();
        running = true;

        log("=== Streaming Server ξεκινάει ===");
        log("Port: " + port + ", Videos Dir: " + videosDir
                + ", SSL: " + useSSL);

        
        log("Σάρωση και προετοιμασία βίντεο...");
        videoManager = new VideoManager(videosDir);
        videoManager.scanAndPrepare();

        List<VideoFile> allVideos = videoManager.getAllVideos();
        log("Έτοιμα " + allVideos.size() + " αρχεία βίντεο.");

        
        if (gui != null) {
            List<String> videoNames = new ArrayList<>();
            for (VideoFile vf : allVideos) {
                videoNames.add(vf.getFileName());
            }
            gui.updateVideoList(videoNames);
        }

        
        if (useSSL) {
            SSLConfig.generateKeystoreIfNeeded();
        }

        
        threadPool = Executors.newCachedThreadPool();

        
        try {
            if (useSSL) {
                SSLServerSocketFactory sslFactory = SSLConfig.getServerSocketFactory();
                if (sslFactory != null) {
                    serverSocket = sslFactory.createServerSocket(port);
                    log("SSL ServerSocket δημιουργήθηκε στο port " + port);
                } else {
                    serverSocket = new ServerSocket(port);
                    log("Fallback σε απλό ServerSocket στο port " + port);
                }
            } else {
                serverSocket = new ServerSocket(port);
                log("ServerSocket δημιουργήθηκε στο port " + port);
            }

            log("Αναμονή για clients...");
            if (gui != null) {
                gui.setServerReady();
            }

            
            while (running) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    int clientId = clientCounter.incrementAndGet();
                    totalConnections++;

                    String clientInfo = "Client #" + clientId + " ("
                            + clientSocket.getInetAddress().getHostAddress()
                            + ":" + clientSocket.getPort() + ")";

                    log("Νέα σύνδεση: " + clientInfo);

                    if (gui != null) {
                        gui.updateClientInfo(clientInfo);
                    }

                    
                    ClientHandler handler = new ClientHandler(
                            clientSocket, videoManager, clientId, this);
                    threadPool.execute(handler);

                } catch (IOException e) {
                    if (running) {
                        log("Σφάλμα αποδοχής σύνδεσης: " + e.getMessage());
                    }
                }
            }

        } catch (IOException e) {
            log("ΣΦΑΛΜΑ: " + e.getMessage());
            logger.severe("Server σφάλμα: " + e.getMessage());
        }
    }

    
    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            logger.warning("Σφάλμα κλεισίματος socket: " + e.getMessage());
        }

        if (threadPool != null) {
            threadPool.shutdownNow();
        }

        long uptime = (System.currentTimeMillis() - startTime) / 1000;
        log("Server σταμάτησε. Uptime: " + uptime + "s, Σύνολο συνδέσεων: "
                + totalConnections);
    }

    
    public void updateStats(String message) {
        log(message);
    }

    
    private void log(String message) {
        logger.info(message);
        if (gui != null) {
            gui.appendLog(message);
        }
    }

    
    public static void main(String[] args) {
        String videosDir = "videos";
        int port = ProtocolUtils.SERVER_CONTROL_PORT;
        boolean useSSL = false;
        boolean headless = false;

        
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port":
                case "-p":
                    port = Integer.parseInt(args[++i]);
                    break;
                case "--dir":
                case "-d":
                    videosDir = args[++i];
                    break;
                case "--ssl":
                    useSSL = true;
                    break;
                case "--headless":
                    headless = true;
                    break;
            }
        }

        if (headless) {
            
            StreamingServer server = new StreamingServer(port, videosDir, useSSL, null);
            server.start();
        } else {
            
            final int finalPort = port;
            final String finalDir = videosDir;
            javax.swing.SwingUtilities.invokeLater(() -> {
                ServerGUI gui = new ServerGUI();
                gui.setVisible(true);
            });
        }
    }
}
