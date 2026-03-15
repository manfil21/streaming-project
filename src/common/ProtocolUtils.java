package common;

import java.util.Arrays;
import java.util.List;


public class ProtocolUtils {

    
    public static final String[] FORMATS = {"avi", "mp4", "mkv"};

    
    public static final String[] RESOLUTIONS = {"240p", "360p", "480p", "720p", "1080p"};

    
    public static final int[][] RESOLUTION_DIMS = {
        {426, 240},   
        {640, 360},   
        {854, 480},   
        {1280, 720},  
        {1920, 1080}  
    };

    
    public static final int[] MAX_BITRATES_KBPS = {700, 1000, 2000, 4000, 6000};

    
    public static final String PROTOCOL_TCP = "TCP";
    public static final String PROTOCOL_UDP = "UDP";
    public static final String PROTOCOL_RTP = "RTP/UDP";

    
    public static final int SERVER_CONTROL_PORT = 5000;
    public static final int STREAMING_BASE_PORT = 5010;

    
    public static int getResolutionIndex(String resolution) {
        for (int i = 0; i < RESOLUTIONS.length; i++) {
            if (RESOLUTIONS[i].equals(resolution)) return i;
        }
        return -1;
    }

    
    public static String getMaxResolutionForBandwidth(double bandwidthKbps) {
        String maxRes = null;
        for (int i = 0; i < MAX_BITRATES_KBPS.length; i++) {
            if (bandwidthKbps >= MAX_BITRATES_KBPS[i]) {
                maxRes = RESOLUTIONS[i];
            } else {
                break;
            }
        }
        return maxRes;
    }

    
    public static boolean resolutionFitsBandwidth(String resolution, double bandwidthKbps) {
        int idx = getResolutionIndex(resolution);
        if (idx == -1) return false;
        return bandwidthKbps >= MAX_BITRATES_KBPS[idx];
    }

    
    public static String getDefaultProtocol(String resolution) {
        switch (resolution) {
            case "240p":
                return PROTOCOL_TCP;
            case "360p":
            case "480p":
                return PROTOCOL_UDP;
            case "720p":
            case "1080p":
                return PROTOCOL_RTP;
            default:
                return PROTOCOL_TCP;
        }
    }

    
    public static int getResolutionHeight(String resolution) {
        return Integer.parseInt(resolution.replace("p", ""));
    }

    
    public static int[] getResolutionDimensions(String resolution) {
        int idx = getResolutionIndex(resolution);
        if (idx == -1) return null;
        return RESOLUTION_DIMS[idx];
    }

    
    public static boolean isValidFormat(String format) {
        for (String f : FORMATS) {
            if (f.equals(format)) return true;
        }
        return false;
    }

    
    public static boolean isValidResolution(String resolution) {
        return getResolutionIndex(resolution) != -1;
    }

    public static List<String> getFormatList() {
        return Arrays.asList(FORMATS);
    }

    public static List<String> getResolutionList() {
        return Arrays.asList(RESOLUTIONS);
    }
}
