package common;

import javax.net.ssl.*;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.KeyStore;
import java.util.logging.Logger;


public class SSLConfig {
    private static final Logger logger = Logger.getLogger(SSLConfig.class.getName());

    private static final String KEYSTORE_FILE = "keystore.jks";
    private static final String KEYSTORE_PASSWORD = "streaming123";
    private static final String KEY_PASSWORD = "streaming123";

    
    public static SSLServerSocketFactory getServerSocketFactory() {
        try {
            KeyStore ks = KeyStore.getInstance("JKS");
            InputStream ksStream = new FileInputStream(KEYSTORE_FILE);
            ks.load(ksStream, KEYSTORE_PASSWORD.toCharArray());
            ksStream.close();

            KeyManagerFactory kmf = KeyManagerFactory.getInstance("SunX509");
            kmf.init(ks, KEY_PASSWORD.toCharArray());

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(kmf.getKeyManagers(), null, null);

            logger.info("SSL Server socket factory δημιουργήθηκε επιτυχώς.");
            return sslContext.getServerSocketFactory();
        } catch (Exception e) {
            logger.warning("Αποτυχία δημιουργίας SSL: " + e.getMessage()
                    + ". Θα χρησιμοποιηθεί απλό socket.");
            return null;
        }
    }

    
    public static SSLSocketFactory getClientSocketFactory() {
        try {
            
            TrustManager[] trustAll = new TrustManager[]{
                new X509TrustManager() {
                    public java.security.cert.X509Certificate[] getAcceptedIssuers() {
                        return null;
                    }
                    public void checkClientTrusted(
                            java.security.cert.X509Certificate[] certs, String authType) {
                    }
                    public void checkServerTrusted(
                            java.security.cert.X509Certificate[] certs, String authType) {
                    }
                }
            };

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAll, new java.security.SecureRandom());

            logger.info("SSL Client socket factory δημιουργήθηκε επιτυχώς.");
            return sslContext.getSocketFactory();
        } catch (Exception e) {
            logger.warning("Αποτυχία δημιουργίας SSL client: " + e.getMessage());
            return null;
        }
    }

    
    public static void generateKeystoreIfNeeded() {
        java.io.File ksFile = new java.io.File(KEYSTORE_FILE);
        if (!ksFile.exists()) {
            logger.info("Δημιουργία keystore...");
            try {
                ProcessBuilder pb = new ProcessBuilder(
                    "keytool", "-genkeypair",
                    "-alias", "streamingserver",
                    "-keyalg", "RSA",
                    "-keysize", "2048",
                    "-validity", "365",
                    "-keystore", KEYSTORE_FILE,
                    "-storepass", KEYSTORE_PASSWORD,
                    "-keypass", KEY_PASSWORD,
                    "-dname", "CN=StreamingServer,OU=Multimedia,O=UNIWA,L=Athens,C=GR"
                );
                pb.inheritIO();
                Process p = pb.start();
                p.waitFor();
                logger.info("Keystore δημιουργήθηκε: " + KEYSTORE_FILE);
            } catch (Exception e) {
                logger.severe("Αποτυχία δημιουργίας keystore: " + e.getMessage());
            }
        }
    }

    public static String getKeystoreFile() {
        return KEYSTORE_FILE;
    }

    public static String getKeystorePassword() {
        return KEYSTORE_PASSWORD;
    }
}
