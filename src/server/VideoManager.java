package server;

import common.ProtocolUtils;
import common.VideoFile;

import ws.schild.jave.Encoder;
import ws.schild.jave.MultimediaObject;
import ws.schild.jave.encode.AudioAttributes;
import ws.schild.jave.encode.EncodingAttributes;
import ws.schild.jave.encode.VideoAttributes;
import ws.schild.jave.info.VideoSize;

import java.io.File;
import java.util.*;
import java.util.logging.Logger;


public class VideoManager {
    private static final Logger logger = Logger.getLogger(VideoManager.class.getName());

    private String videosDir;
    private List<VideoFile> allVideos;

    
    private Map<String, Integer> movieMaxResolution;

    public VideoManager(String videosDir) {
        this.videosDir = videosDir;
        this.allVideos = new ArrayList<>();
        this.movieMaxResolution = new HashMap<>();
    }

    
    public void scanAndPrepare() {
        logger.info("Σάρωση φακέλου: " + videosDir);

        File dir = new File(videosDir);
        if (!dir.exists() || !dir.isDirectory()) {
            logger.severe("Ο φάκελος " + videosDir + " δεν υπάρχει!");
            dir.mkdirs();
            return;
        }

        
        Map<String, List<VideoFile>> existingByMovie = new HashMap<>();

        File[] files = dir.listFiles();
        if (files == null) return;

        for (File f : files) {
            if (!f.isFile()) continue;
            String name = f.getName();

            VideoFile vf = VideoFile.fromFileName(name);
            if (vf == null) continue;
            if (!ProtocolUtils.isValidFormat(vf.getFormat())) continue;
            if (!ProtocolUtils.isValidResolution(vf.getResolution())) continue;

            existingByMovie.computeIfAbsent(vf.getMovieName(), k -> new ArrayList<>()).add(vf);

            
            int resIdx = ProtocolUtils.getResolutionIndex(vf.getResolution());
            Integer currentMax = movieMaxResolution.get(vf.getMovieName());
            if (currentMax == null || resIdx > currentMax) {
                movieMaxResolution.put(vf.getMovieName(), resIdx);
            }
        }

        logger.info("Βρέθηκαν " + existingByMovie.size() + " ταινίες.");

        
        for (Map.Entry<String, List<VideoFile>> entry : existingByMovie.entrySet()) {
            String movieName = entry.getKey();
            List<VideoFile> existing = entry.getValue();
            int maxResIdx = movieMaxResolution.getOrDefault(movieName, 0);

            
            VideoFile source = findBestSource(existing);
            if (source == null) continue;

            logger.info("Ταινία: " + movieName + ", μέγιστη ανάλυση: "
                    + ProtocolUtils.RESOLUTIONS[maxResIdx]
                    + ", πηγαίο αρχείο: " + source.getFileName());

            
            for (String fmt : ProtocolUtils.FORMATS) {
                for (int r = 0; r <= maxResIdx; r++) {
                    String res = ProtocolUtils.RESOLUTIONS[r];
                    VideoFile target = new VideoFile(movieName, fmt, res);

                    if (fileExists(target)) {
                        allVideos.add(target);
                        logger.fine("Υπάρχει ήδη: " + target.getFileName());
                    } else {
                        boolean success = convertWithJave2(source, target);
                        if (success) {
                            allVideos.add(target);
                            logger.info("Δημιουργήθηκε: " + target.getFileName());
                        } else {
                            logger.warning("Αποτυχία δημιουργίας: " + target.getFileName());
                        }
                    }
                }
            }
        }

        logger.info("Συνολικά διαθέσιμα αρχεία: " + allVideos.size());
    }

    
    private VideoFile findBestSource(List<VideoFile> existing) {
        VideoFile best = null;
        int bestIdx = -1;
        for (VideoFile vf : existing) {
            int idx = ProtocolUtils.getResolutionIndex(vf.getResolution());
            if (idx > bestIdx) {
                bestIdx = idx;
                best = vf;
            }
        }
        return best;
    }

    
    private boolean fileExists(VideoFile vf) {
        File f = new File(videosDir, vf.getFileName());
        return f.exists();
    }

    
    private boolean convertWithJave2(VideoFile source, VideoFile target) {
        try {
            File sourceFile = new File(videosDir, source.getFileName());
            File targetFile = new File(videosDir, target.getFileName());

            int[] dims = ProtocolUtils.getResolutionDimensions(target.getResolution());
            if (dims == null) return false;

            
            VideoAttributes videoAttr = new VideoAttributes();
            videoAttr.setSize(new VideoSize(dims[0], dims[1]));

            
            switch (target.getFormat()) {
                case "mp4":
                    videoAttr.setCodec("libx264");
                    break;
                case "avi":
                    videoAttr.setCodec("mpeg4");
                    break;
                case "mkv":
                    videoAttr.setCodec("libx264");
                    break;
            }

            
            AudioAttributes audioAttr = new AudioAttributes();
            switch (target.getFormat()) {
                case "mp4":
                case "mkv":
                    audioAttr.setCodec("aac");
                    break;
                case "avi":
                    audioAttr.setCodec("mp3");
                    break;
            }
            audioAttr.setChannels(2);
            audioAttr.setSamplingRate(44100);

            
            EncodingAttributes attrs = new EncodingAttributes();
            
            String outputFormat;
            switch (target.getFormat()) {
                case "mkv":
                    outputFormat = "matroska";  
                    break;
                case "avi":
                    outputFormat = "avi";
                    break;
                case "mp4":
                    outputFormat = "mp4";
                    break;
                default:
                    outputFormat = target.getFormat();
            }
            attrs.setOutputFormat(outputFormat);
            attrs.setVideoAttributes(videoAttr);
            attrs.setAudioAttributes(audioAttr);

            
            Encoder encoder = new Encoder();
            MultimediaObject multimediaObject = new MultimediaObject(sourceFile);

            logger.info("JAVE2 μετατροπή: " + source.getFileName()
                    + " -> " + target.getFileName());

            encoder.encode(multimediaObject, targetFile, attrs);

            logger.info("Μετατροπή ολοκληρώθηκε: " + target.getFileName());
            return true;

        } catch (Exception e) {
            logger.severe("JAVE2 σφάλμα μετατροπής: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    
    public List<VideoFile> filterVideos(String format, double bandwidthKbps) {
        List<VideoFile> filtered = new ArrayList<>();

        String maxRes = ProtocolUtils.getMaxResolutionForBandwidth(bandwidthKbps);
        if (maxRes == null) {
            logger.warning("Bandwidth πολύ χαμηλό: " + bandwidthKbps + " Kbps");
            return filtered;
        }

        int maxResIdx = ProtocolUtils.getResolutionIndex(maxRes);

        for (VideoFile vf : allVideos) {
            if (!vf.getFormat().equals(format)) continue;
            int resIdx = ProtocolUtils.getResolutionIndex(vf.getResolution());
            if (resIdx <= maxResIdx) {
                filtered.add(vf);
            }
        }

        
        filtered.sort((a, b) -> {
            int cmp = a.getMovieName().compareTo(b.getMovieName());
            if (cmp != 0) return cmp;
            return ProtocolUtils.getResolutionIndex(a.getResolution())
                    - ProtocolUtils.getResolutionIndex(b.getResolution());
        });

        logger.info("Φιλτραρισμένα αρχεία (" + format + ", " + bandwidthKbps
                + " Kbps): " + filtered.size());
        return filtered;
    }

    
    public List<VideoFile> getAllVideos() {
        return Collections.unmodifiableList(allVideos);
    }

   
    public String getVideosDir() {
        return videosDir;
    }

    
    public List<String> getMovieNames() {
        Set<String> names = new TreeSet<>();
        for (VideoFile vf : allVideos) {
            names.add(vf.getMovieName());
        }
        return new ArrayList<>(names);
    }
}
