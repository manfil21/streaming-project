package common;

import java.io.Serializable;


public class VideoFile implements Serializable {
    private static final long serialVersionUID = 1L;

    private String movieName;   
    private String format;      
    private String resolution;  

    public VideoFile(String movieName, String format, String resolution) {
        this.movieName = movieName;
        this.format = format;
        this.resolution = resolution;
    }

    public String getMovieName() {
        return movieName;
    }

    public String getFormat() {
        return format;
    }

    public String getResolution() {
        return resolution;
    }

    
    public String getFileName() {
        return movieName + "-" + resolution + "." + format;
    }

    
    public static VideoFile fromFileName(String fileName) {
        
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex == -1) return null;

        String format = fileName.substring(dotIndex + 1);
        String nameWithoutExt = fileName.substring(0, dotIndex);

        
        int lastDash = nameWithoutExt.lastIndexOf('-');
        if (lastDash == -1) return null;

        String resolution = nameWithoutExt.substring(lastDash + 1);
        String movieName = nameWithoutExt.substring(0, lastDash);

        return new VideoFile(movieName, format, resolution);
    }

    @Override
    public String toString() {
        return getFileName();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        VideoFile other = (VideoFile) obj;
        return movieName.equals(other.movieName)
                && format.equals(other.format)
                && resolution.equals(other.resolution);
    }

    @Override
    public int hashCode() {
        return (movieName + format + resolution).hashCode();
    }
}
