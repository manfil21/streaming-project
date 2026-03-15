package server;

import common.ProtocolUtils;
import common.SessionStats;
import common.VideoFile;

import java.io.*;
import java.net.Socket;
import java.util.List;
import java.util.logging.Logger;

public class ClientHandler implements Runnable {
    private static final Logger logger = Logger.getLogger(ClientHandler.class.getName());

    private Socket socket;
    private VideoManager videoManager;
    private int clientId;
    private StreamingServer server;

    
    private SessionStats stats;
    private String clientInfo;

    
    private Process currentStreamProcess;
    private VideoFile currentVideo;
    private String currentProtocol;
    private int streamPort;
    private String clientAddress;
    private double currentBandwidthKbps;
    private String currentFormat;

    public ClientHandler(Socket socket, VideoManager videoManager,
                         int clientId, StreamingServer server) {
        this.socket = socket;
        this.videoManager = videoManager;
        this.clientId = clientId;
        this.server = server;
        this.clientAddress = socket.getInetAddress().getHostAddress();
        this.clientInfo = clientAddress + ":" + socket.getPort();
    }

    @Override
    public void run() {
        logger.info("Client #" + clientId + " συνδέθηκε: " + clientInfo);
        stats = new SessionStats(clientId, clientInfo);

        
        try {
            socket.setSoTimeout(300000); 
        } catch (Exception e) {
            logger.warning("Αποτυχία ορισμού socket timeout: " + e.getMessage());
        }

        try (
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            
            String request = in.readLine();
            if (request == null) {
                logger.warning("Client #" + clientId + ": κενό αίτημα.");
                return;
            }

            logger.info("Client #" + clientId + " αίτημα: " + request);

            String[] parts = request.split("\\|");
            if (parts.length < 2) {
                out.println("ERROR|Μη έγκυρο αίτημα");
                return;
            }

            currentBandwidthKbps = Double.parseDouble(parts[0]);
            currentFormat = parts[1].trim().toLowerCase();

           
            stats.recordInitialInfo(currentBandwidthKbps, currentFormat);

            logger.info("Client #" + clientId + ": bandwidth=" + currentBandwidthKbps
                    + " Kbps, format=" + currentFormat);

           
            List<VideoFile> filtered = videoManager.filterVideos(
                    currentFormat, currentBandwidthKbps);

            if (filtered.isEmpty()) {
                out.println("ERROR|Δεν βρέθηκαν κατάλληλα αρχεία");
                return;
            }

            for (VideoFile vf : filtered) {
                out.println(vf.getFileName());
            }
            out.println("END");

            logger.info("Client #" + clientId + ": στάλθηκαν "
                    + filtered.size() + " αρχεία.");

            if (server != null) {
                server.updateStats("Client #" + clientId + ": λίστα "
                        + filtered.size() + " αρχείων");
            }

            
            String selection = in.readLine();
            if (selection == null) {
                logger.warning("Client #" + clientId + ": δεν επέλεξε αρχείο.");
                return;
            }

            logger.info("Client #" + clientId + " επιλογή: " + selection);

            String[] selParts = selection.split("\\|");
            if (selParts.length < 2) {
                out.println("ERROR|Μη έγκυρη επιλογή");
                return;
            }

            String selectedFile = selParts[0].trim();
            currentProtocol = selParts[1].trim();

            
            currentVideo = null;
            for (VideoFile vf : filtered) {
                if (vf.getFileName().equals(selectedFile)) {
                    currentVideo = vf;
                    break;
                }
            }

            if (currentVideo == null) {
                out.println("ERROR|Αρχείο δεν βρέθηκε: " + selectedFile);
                return;
            }

            
            streamPort = ProtocolUtils.STREAMING_BASE_PORT + clientId;

            logger.info("Client #" + clientId + ": streaming " + selectedFile
                    + " μέσω " + currentProtocol + " στο port " + streamPort);

            
            if (ProtocolUtils.PROTOCOL_TCP.equals(currentProtocol)) {
                currentStreamProcess = startStreaming(currentVideo, currentProtocol,
                        clientAddress, streamPort);
                if (currentStreamProcess == null) {
                    out.println("ERROR|Αποτυχία εκκίνησης streaming");
                    return;
                }
                Thread.sleep(800);
                out.println("STREAMING|" + streamPort);
            } else {
                out.println("STREAMING|" + streamPort);
                Thread.sleep(500);
                currentStreamProcess = startStreaming(currentVideo, currentProtocol,
                        clientAddress, streamPort);
                if (currentStreamProcess == null) {
                    out.println("ERROR|Αποτυχία εκκίνησης streaming");
                    return;
                }
            }

            
            int resIdx = ProtocolUtils.getResolutionIndex(currentVideo.getResolution());
            double bitrateKbps = (resIdx >= 0 && resIdx < ProtocolUtils.MAX_BITRATES_KBPS.length)
                    ? ProtocolUtils.MAX_BITRATES_KBPS[resIdx] : 0;

            SessionStats.PlaybackRecord record = stats.startPlaybackRecord(
                    selectedFile, currentProtocol,
                    currentVideo.getResolution(), bitrateKbps);

            if (server != null) {
                server.updateStats("Client #" + clientId
                        + ": streaming " + selectedFile
                        + " [" + currentVideo.getResolution() + "]");
            }

            
            boolean streaming = true;
            while (streaming) {
                String msg = in.readLine();
                if (msg == null) {
                    
                    logger.info("Client #" + clientId + " αποσυνδέθηκε.");
                    break;
                }

                if (msg.equals("STOP")) {
                    logger.info("Client #" + clientId + " ζήτησε τερματισμό.");
                    streaming = false;

                } else if (msg.startsWith("ADAPTIVE|")) {
                    
                    handleAdaptiveRequest(msg, out, record);
                }
            }

            
            stopCurrentStream();
            stats.endPlaybackRecord(record);

            out.println("DONE");

            
            out.println("STATS|" + stats.getPlaybackRecords().size()
                    + "|" + stats.getQualityChanges().size()
                    + "|" + (stats.getSessionDurationMs() / 1000) + "s");

        } catch (Exception e) {
            logger.severe("Client #" + clientId + " σφάλμα: " + e.getMessage());
            e.printStackTrace();
        } finally {
            stopCurrentStream();
            stats.endSession();

            try {
                socket.close();
            } catch (IOException e) {
                
            }

            
            logger.info(stats.getSummary());

            if (server != null) {
                server.updateStats("Client #" + clientId + " αποσυνδέθηκε ("
                        + (stats.getSessionDurationMs() / 1000) + "s, "
                        + stats.getQualityChanges().size() + " αλλαγές ποιότητας)");
            }
        }
    }

    
    private void handleAdaptiveRequest(String msg, PrintWriter out,
                                        SessionStats.PlaybackRecord record) {
        try {
            String[] adaptParts = msg.split("\\|");
            double newBandwidth = Double.parseDouble(adaptParts[1]);

            String oldResolution = currentVideo.getResolution();
            String newMaxRes = ProtocolUtils.getMaxResolutionForBandwidth(newBandwidth);

            if (newMaxRes == null) {
                logger.warning("Client #" + clientId
                        + ": adaptive - bandwidth πολύ χαμηλό: " + newBandwidth);
                out.println("ADAPTIVE_RESULT|ERROR|Bandwidth πολύ χαμηλό");
                return;
            }

            
            if (newMaxRes.equals(oldResolution)) {
                out.println("ADAPTIVE_RESULT|SAME|" + oldResolution);
                return;
            }

            
            String movieName = currentVideo.getMovieName();
            VideoFile newVideo = new VideoFile(movieName,
                    currentVideo.getFormat(), newMaxRes);

            
            boolean found = false;
            for (VideoFile vf : videoManager.getAllVideos()) {
                if (vf.equals(newVideo)) {
                    found = true;
                    break;
                }
            }

            if (!found) {
                
                int maxIdx = ProtocolUtils.getResolutionIndex(newMaxRes);
                found = false;
                for (int i = maxIdx; i >= 0; i--) {
                    VideoFile candidate = new VideoFile(movieName,
                            currentVideo.getFormat(), ProtocolUtils.RESOLUTIONS[i]);
                    for (VideoFile vf : videoManager.getAllVideos()) {
                        if (vf.equals(candidate)) {
                            newVideo = candidate;
                            found = true;
                            break;
                        }
                    }
                    if (found) break;
                }
            }

            if (!found) {
                out.println("ADAPTIVE_RESULT|ERROR|Δεν βρέθηκε κατάλληλο αρχείο");
                return;
            }

            logger.info("Client #" + clientId + ": ADAPTIVE " + oldResolution
                    + " -> " + newVideo.getResolution()
                    + " (bandwidth: " + newBandwidth + " Kbps)");

            
            stats.recordQualityChange(oldResolution, newVideo.getResolution(),
                    newBandwidth, "bandwidth_change");

            
            stopCurrentStream();

            
            currentVideo = newVideo;
            currentBandwidthKbps = newBandwidth;

            Thread.sleep(300);

            currentStreamProcess = startStreaming(currentVideo, currentProtocol,
                    clientAddress, streamPort);

            if (currentStreamProcess != null) {
                out.println("ADAPTIVE_RESULT|OK|" + newVideo.getResolution()
                        + "|" + newVideo.getFileName());

                if (server != null) {
                    server.updateStats("Client #" + clientId
                            + ": adaptive -> " + newVideo.getResolution());
                }
            } else {
                out.println("ADAPTIVE_RESULT|ERROR|Αποτυχία εκκίνησης νέου stream");
            }

        } catch (Exception e) {
            logger.severe("Client #" + clientId + " adaptive error: " + e.getMessage());
            out.println("ADAPTIVE_RESULT|ERROR|" + e.getMessage());
        }
    }

    
    private void stopCurrentStream() {
        if (currentStreamProcess != null && currentStreamProcess.isAlive()) {
            currentStreamProcess.destroyForcibly();
            try {
                currentStreamProcess.waitFor();
            } catch (InterruptedException e) {
                
            }
            currentStreamProcess = null;
            logger.info("Client #" + clientId + ": streaming σταμάτησε.");
        }
    }

   
    private Process startStreaming(VideoFile video, String protocol,
                                  String clientAddress, int port) {
        try {
            String inputPath = videoManager.getVideosDir() + File.separator
                    + video.getFileName();

            List<String> command = new java.util.ArrayList<>();
            command.add("ffmpeg");
            command.add("-re");  

            
            command.add("-fflags");
            command.add("+genpts");
            command.add("-thread_queue_size");
            command.add("512");

            command.add("-i");
            command.add(inputPath);

            
            command.add("-bufsize");
            command.add("3000k");
            command.add("-maxrate");
            command.add(getMaxRateForResolution(video.getResolution()));

            switch (protocol) {
                case ProtocolUtils.PROTOCOL_TCP:
                  command.add("-f");
                  command.add("mpegts");
                  command.add("-c:v");
                  command.add("mpeg2video");
                  command.add("-c:a");
                  command.add("mp2");
                  command.add("tcp://0.0.0.0:" + port + "?listen=1");
                  break;

                case ProtocolUtils.PROTOCOL_UDP:
                    command.add("-f");
                    command.add("mpegts");
                    command.add("-c:v");
                    command.add("mpeg2video");
                    command.add("-c:a");
                    command.add("mp2");
                    
                    command.add("udp://" + clientAddress + ":" + port
                            + "?pkt_size=1316&buffer_size=65536");
                    break;

                case ProtocolUtils.PROTOCOL_RTP:
                    command.add("-f");
                    command.add("rtp_mpegts");
                    command.add("-c:v");
                    command.add("mpeg2video");
                    command.add("-c:a");
                    command.add("mp2");
                    command.add("rtp://" + clientAddress + ":" + port);
                    break;

                default:
                    logger.warning("Άγνωστο πρωτόκολλο: " + protocol);
                    return null;
            }

            logger.info("FFMPEG streaming command: " + String.join(" ", command));

            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();

            
            new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        logger.fine("FFMPEG[Client#" + clientId + "]: " + line);
                    }
                } catch (IOException e) {
                    
                }
            }).start();

            return process;

        } catch (Exception e) {
            logger.severe("Σφάλμα εκκίνησης streaming: " + e.getMessage());
            return null;
        }
    }

    
    private String getMaxRateForResolution(String resolution) {
        switch (resolution) {
            case "240p":  return "700k";
            case "360p":  return "1000k";
            case "480p":  return "2000k";
            case "720p":  return "4000k";
            case "1080p": return "6000k";
            default:      return "2000k";
        }
    }

    public int getClientId() {
        return clientId;
    }

    public String getClientInfo() {
        return clientInfo;
    }
}
