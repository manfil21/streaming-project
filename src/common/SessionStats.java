package common;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.logging.Logger;


public class SessionStats implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = Logger.getLogger(SessionStats.class.getName());

    private int clientId;
    private String clientAddress;
    private long sessionStartTime;
    private long sessionEndTime;
    private double initialBandwidthKbps;
    private String selectedFormat;

    
    private List<PlaybackRecord> playbackRecords;

    
    private List<QualityChangeEvent> qualityChanges;

    
    public static class PlaybackRecord implements Serializable {
        private static final long serialVersionUID = 1L;
        public String fileName;
        public String protocol;
        public String resolution;
        public long startTime;
        public long endTime;
        public long durationMs;
        public double bitrateKbps;
        public long bytesTransferred;

        @Override
        public String toString() {
            return String.format("PlaybackRecord{file=%s, protocol=%s, res=%s, "
                            + "duration=%ds, bitrate=%.0fKbps, bytes=%d}",
                    fileName, protocol, resolution,
                    durationMs / 1000, bitrateKbps, bytesTransferred);
        }
    }

    
    public static class QualityChangeEvent implements Serializable {
        private static final long serialVersionUID = 1L;
        public long timestamp;
        public String fromResolution;
        public String toResolution;
        public double measuredBandwidthKbps;
        public String reason;

        @Override
        public String toString() {
            return String.format("QualityChange{%s->%s, bandwidth=%.0fKbps, reason=%s}",
                    fromResolution, toResolution, measuredBandwidthKbps, reason);
        }
    }

    public SessionStats(int clientId, String clientAddress) {
        this.clientId = clientId;
        this.clientAddress = clientAddress;
        this.sessionStartTime = System.currentTimeMillis();
        this.playbackRecords = new ArrayList<>();
        this.qualityChanges = new ArrayList<>();
    }

    
    public void recordInitialInfo(double bandwidthKbps, String format) {
        this.initialBandwidthKbps = bandwidthKbps;
        this.selectedFormat = format;
        logger.info("[Stats Client#" + clientId + "] Bandwidth: "
                + bandwidthKbps + " Kbps, Format: " + format);
    }

    
    public PlaybackRecord startPlaybackRecord(String fileName, String protocol,
                                               String resolution, double bitrateKbps) {
        PlaybackRecord record = new PlaybackRecord();
        record.fileName = fileName;
        record.protocol = protocol;
        record.resolution = resolution;
        record.bitrateKbps = bitrateKbps;
        record.startTime = System.currentTimeMillis();
        record.bytesTransferred = 0;
        playbackRecords.add(record);

        logger.info("[Stats Client#" + clientId + "] Playback started: "
                + fileName + " (" + resolution + ") via " + protocol);
        return record;
    }

    
    public void endPlaybackRecord(PlaybackRecord record) {
        record.endTime = System.currentTimeMillis();
        record.durationMs = record.endTime - record.startTime;
        logger.info("[Stats Client#" + clientId + "] Playback ended: " + record);
    }

    
    public void recordQualityChange(String fromRes, String toRes,
                                     double bandwidth, String reason) {
        QualityChangeEvent event = new QualityChangeEvent();
        event.timestamp = System.currentTimeMillis();
        event.fromResolution = fromRes;
        event.toResolution = toRes;
        event.measuredBandwidthKbps = bandwidth;
        event.reason = reason;
        qualityChanges.add(event);

        logger.info("[Stats Client#" + clientId + "] Quality change: " + event);
    }

    
    public void endSession() {
        this.sessionEndTime = System.currentTimeMillis();
        logger.info("[Stats Client#" + clientId + "] Session ended. " + getSummary());
    }

    
    public String getSummary() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss");
        long totalDuration = (sessionEndTime > 0 ? sessionEndTime : System.currentTimeMillis())
                - sessionStartTime;

        StringBuilder sb = new StringBuilder();
        sb.append("=== Session Stats Client#").append(clientId).append(" ===\n");
        sb.append("  Διεύθυνση: ").append(clientAddress).append("\n");
        sb.append("  Αρχικό bandwidth: ")
                .append(String.format("%.0f", initialBandwidthKbps)).append(" Kbps\n");
        sb.append("  Format: ").append(selectedFormat).append("\n");
        sb.append("  Συνολική διάρκεια session: ")
                .append(totalDuration / 1000).append("s\n");
        sb.append("  Αναπαραγωγές: ").append(playbackRecords.size()).append("\n");

        for (int i = 0; i < playbackRecords.size(); i++) {
            PlaybackRecord pr = playbackRecords.get(i);
            sb.append("    ").append(i + 1).append(". ").append(pr).append("\n");
        }

        sb.append("  Αλλαγές ποιότητας: ").append(qualityChanges.size()).append("\n");
        for (QualityChangeEvent qc : qualityChanges) {
            sb.append("    - ").append(qc).append("\n");
        }

        return sb.toString();
    }

    
    public int getClientId() { return clientId; }
    public double getInitialBandwidthKbps() { return initialBandwidthKbps; }
    public List<PlaybackRecord> getPlaybackRecords() { return playbackRecords; }
    public List<QualityChangeEvent> getQualityChanges() { return qualityChanges; }
    public long getSessionDurationMs() {
        return (sessionEndTime > 0 ? sessionEndTime : System.currentTimeMillis())
                - sessionStartTime;
    }
}
