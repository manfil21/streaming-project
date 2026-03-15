package client;

import common.ProtocolUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;


public class MediaPlayer {
    private static final Logger logger = Logger.getLogger(MediaPlayer.class.getName());

    private static final int BUFFER_SIZE_KB = 2048;
    private static final int PROBE_SIZE = 5000000;
    private static final int ANALYZE_DURATION = 5000000;

    private Process playbackProcess;
    private Process recordProcess;
    private boolean isPlaying;
    private boolean isRecording;
    private String currentFile;
    private String currentProtocol;

    public MediaPlayer() {
        this.isPlaying = false;
        this.isRecording = false;
    }

   
    public boolean startPlayback(String protocol, int port, String fileName) {
        this.currentFile = fileName;
        this.currentProtocol = protocol;

        try {
            List<String> command = new ArrayList<>();
            command.add("ffplay");

            command.add("-probesize");
            command.add(String.valueOf(PROBE_SIZE));

            command.add("-analyzeduration");
            command.add(String.valueOf(ANALYZE_DURATION));

            switch (protocol) {
                case ProtocolUtils.PROTOCOL_TCP:
                    
                    break;

                case ProtocolUtils.PROTOCOL_UDP:
                    command.add("-fflags");
                    command.add("+discardcorrupt");
                    command.add("-flags");
                    command.add("low_delay");
                    command.add("-buffer_size");
                    command.add(String.valueOf(BUFFER_SIZE_KB * 1024));
                    break;

                case ProtocolUtils.PROTOCOL_RTP:
                    command.add("-fflags");
                    command.add("+discardcorrupt+genpts");
                    command.add("-reorder_queue_size");
                    command.add("500");
                    break;
            }

            command.add("-window_title");
            command.add("Streaming: " + fileName);

            command.add("-autoexit");

            
            String streamUrl = buildStreamUrl(protocol, port);
            command.add(streamUrl);

            logger.info("Εκκίνηση ffplay: " + String.join(" ", command));

            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            playbackProcess = pb.start();

            new Thread(() -> readProcessOutput(playbackProcess, "ffplay"),
                    "ffplay-output-reader").start();

            
            int waitMs = ProtocolUtils.PROTOCOL_TCP.equals(protocol) ? 3000 : 1000;
            try {
                Thread.sleep(waitMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            if (playbackProcess == null || !playbackProcess.isAlive()) {
                logger.severe("Το ffplay έκλεισε αμέσως. Πιθανό πρόβλημα στο stream.");
                playbackProcess = null;
                isPlaying = false;
                return false;
            }

            isPlaying = true;
            logger.info("Αναπαραγωγή ξεκίνησε: " + fileName + " via " + protocol);
            return true;

        } catch (Exception e) {
            logger.severe("Σφάλμα εκκίνησης αναπαραγωγής: " + e.getMessage());
            return false;
        }
    }

    
    public boolean startRecording(String protocol, int port, String outputFile) {
        try {
            List<String> command = new ArrayList<>();
            command.add("ffmpeg");
            command.add("-i");
            command.add(buildStreamUrl(protocol, port));
            command.add("-c");
            command.add("copy");
            command.add("-y");
            command.add(outputFile);

            logger.info("Εκκίνηση εγγραφής: " + String.join(" ", command));

            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            recordProcess = pb.start();

            new Thread(() -> readProcessOutput(recordProcess, "record"),
                    "ffmpeg-record-output-reader").start();

            isRecording = true;
            logger.info("Εγγραφή ξεκίνησε: " + outputFile);
            return true;

        } catch (Exception e) {
            logger.severe("Σφάλμα εκκίνησης εγγραφής: " + e.getMessage());
            return false;
        }
    }

    
    private String buildStreamUrl(String protocol, int port) {
        switch (protocol) {
            case ProtocolUtils.PROTOCOL_TCP:
                return "tcp://127.0.0.1:" + port + "?timeout=5000000";
            case ProtocolUtils.PROTOCOL_UDP:
                return "udp://127.0.0.1:" + port;
            case ProtocolUtils.PROTOCOL_RTP:
                return "rtp://127.0.0.1:" + port;
            default:
                return "tcp://127.0.0.1:" + port + "?timeout=5000000";
        }
    }

    public void stopPlayback() {
        if (playbackProcess != null) {
            playbackProcess.destroyForcibly();
            try {
                playbackProcess.waitFor();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            playbackProcess = null;
        }
        isPlaying = false;
        logger.info("Αναπαραγωγή σταμάτησε.");
    }

    public void stopRecording() {
        if (recordProcess != null) {
            try {
                OutputStream os = recordProcess.getOutputStream();
                os.write('q');
                os.flush();
            } catch (IOException e) {
                recordProcess.destroyForcibly();
            }

            try {
                recordProcess.waitFor();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            recordProcess = null;
        }
        isRecording = false;
        logger.info("Εγγραφή σταμάτησε.");
    }

    public void stopAll() {
        stopPlayback();
        stopRecording();
    }

    private void readProcessOutput(Process process, String label) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                logger.info("[" + label + "] " + line);
            }
        } catch (IOException e) {
            
        }
    }

    public boolean isPlaying() {
        return playbackProcess != null && playbackProcess.isAlive();
    }

    public boolean isRecording() {
        return recordProcess != null && recordProcess.isAlive();
    }

    public String getCurrentFile() {
        return currentFile;
    }

    public String getCurrentProtocol() {
        return currentProtocol;
    }
}
