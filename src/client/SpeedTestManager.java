package client;

import fr.bmartel.speedtest.SpeedTestReport;
import fr.bmartel.speedtest.SpeedTestSocket;
import fr.bmartel.speedtest.inter.ISpeedTestListener;
import fr.bmartel.speedtest.model.SpeedTestError;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;


public class SpeedTestManager {

    private static final Logger logger = Logger.getLogger(SpeedTestManager.class.getName());

    private static final int TEST_DURATION_MS = 5000;   
    private static final int WAIT_TIMEOUT_SEC = 15;

    // HTTP-only URLs
    private static final String[] SPEED_TEST_URLS = {
            "http://speedtest.tele2.net/100MB.zip",
            "http://speedtest1.serverius.net/files/100mb.bin",
            "http://speedtest.wtnet.de/files/100mb.bin",
            "http://ovh.net/files/1Mb.dat"
    };

    private double downloadSpeedKbps;
    private boolean testCompleted;
    private boolean speedMeasurementAvailable;
    private boolean manualOverride;
    private String lastError;
    private double lastProgressSpeedKbps;

    public SpeedTestManager() {
        resetState();
    }

    private void resetState() {
        this.downloadSpeedKbps = 0;
        this.testCompleted = false;
        this.speedMeasurementAvailable = false;
        this.manualOverride = false;
        this.lastError = null;
        this.lastProgressSpeedKbps = 0;
    }

    
    public void runSpeedTest() {
        resetState();
        logger.info("Έναρξη speed test (5 sec download test)...");

        for (String testUrl : SPEED_TEST_URLS) {
            logger.info("Δοκιμή speed test URL: " + testUrl);
            if (runSingleSpeedTest(testUrl)) {
                logger.info("Speed test επιτυχές από: " + testUrl);
                return;
            }
            logger.warning("Αποτυχία speed test από: " + testUrl);
        }

        testCompleted = true;
        speedMeasurementAvailable = false;
        downloadSpeedKbps = 0;

        if (lastError == null || lastError.trim().isEmpty()) {
            lastError = "Όλα τα speed test URLs απέτυχαν.";
        }

        logger.warning(lastError);
    }

    
    private boolean runSingleSpeedTest(String url) {
        CountDownLatch latch = new CountDownLatch(1);
        SpeedTestSocket speedTestSocket = new SpeedTestSocket();

        final double[] localProgressKbps = {0};
        final boolean[] success = {false};
        final String[] localError = {null};

        speedTestSocket.setSocketTimeout(TEST_DURATION_MS + 5000);

        speedTestSocket.addSpeedTestListener(new ISpeedTestListener() {

            @Override
            public void onCompletion(SpeedTestReport report) {
                double finalSpeedKbps =
                        report.getTransferRateBit().doubleValue() / 1000.0;

                if (finalSpeedKbps > 0) {
                    downloadSpeedKbps = finalSpeedKbps;
                    lastProgressSpeedKbps = finalSpeedKbps;
                    speedMeasurementAvailable = true;
                    testCompleted = true;
                    manualOverride = false;
                    lastError = null;
                    success[0] = true;

                    logger.info("[COMPLETED] Speed: "
                            + String.format("%.2f", downloadSpeedKbps) + " Kbps ("
                            + String.format("%.2f", downloadSpeedKbps / 1000.0) + " Mbps)");
                } else {
                    localError[0] = "Το test ολοκληρώθηκε χωρίς έγκυρη μέτρηση.";
                }

                latch.countDown();
            }

            @Override
            public void onError(SpeedTestError speedTestError, String errorMessage) {
                localError[0] = "Speed test error: " + speedTestError + " - " + errorMessage;
                logger.warning(localError[0]);

                
                if (localProgressKbps[0] > 0) {
                    downloadSpeedKbps = localProgressKbps[0];
                    lastProgressSpeedKbps = localProgressKbps[0];
                    speedMeasurementAvailable = true;
                    testCompleted = true;
                    manualOverride = false;
                    lastError = localError[0];
                    success[0] = true;

                    logger.info("Χρήση τελευταίας διαθέσιμης μέτρησης προόδου: "
                            + String.format("%.2f", downloadSpeedKbps) + " Kbps");
                }

                latch.countDown();
            }

            @Override
            public void onProgress(float percent, SpeedTestReport report) {
                double currentSpeedKbps =
                        report.getTransferRateBit().doubleValue() / 1000.0;

                if (currentSpeedKbps > 0) {
                    localProgressKbps[0] = currentSpeedKbps;
                    lastProgressSpeedKbps = currentSpeedKbps;
                }

                logger.fine("[PROGRESS] "
                        + String.format("%.1f", percent) + "% - "
                        + String.format("%.2f", currentSpeedKbps) + " Kbps");
            }
        });

        try {
            speedTestSocket.startFixedDownload(url, TEST_DURATION_MS);

            boolean finished = latch.await(WAIT_TIMEOUT_SEC, TimeUnit.SECONDS);

            if (!finished) {
                localError[0] = "Speed test timeout μετά από " + WAIT_TIMEOUT_SEC + "s.";
                logger.warning(localError[0]);

                
                if (localProgressKbps[0] > 0) {
                    downloadSpeedKbps = localProgressKbps[0];
                    lastProgressSpeedKbps = localProgressKbps[0];
                    speedMeasurementAvailable = true;
                    testCompleted = true;
                    manualOverride = false;
                    lastError = localError[0];
                    success[0] = true;

                    logger.info("Χρήση τελευταίας διαθέσιμης μέτρησης λόγω timeout: "
                            + String.format("%.2f", downloadSpeedKbps) + " Kbps");
                }
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            localError[0] = "Speed test interrupted: " + e.getMessage();
            logger.warning(localError[0]);
        } catch (Exception e) {
            localError[0] = "Γενικό σφάλμα speed test: " + e.getMessage();
            logger.warning(localError[0]);
        } finally {
            try {
                speedTestSocket.forceStopTask();
            } catch (Exception ignored) {
            }
        }

        if (success[0]) {
            return true;
        }

        testCompleted = false;
        speedMeasurementAvailable = false;
        downloadSpeedKbps = 0;

        if (localError[0] != null) {
            lastError = localError[0];
        }

        return false;
    }

    
    public void setManualSpeed(double speedKbps) {
        this.downloadSpeedKbps = speedKbps;
        this.testCompleted = true;
        this.speedMeasurementAvailable = speedKbps > 0;
        this.manualOverride = true;
        this.lastError = null;
        this.lastProgressSpeedKbps = speedKbps;

        logger.info("Manual speed ορίστηκε: " + speedKbps + " Kbps");
    }

    public double getDownloadSpeedKbps() {
        return downloadSpeedKbps;
    }

    public double getDownloadSpeedMbps() {
        return downloadSpeedKbps / 1000.0;
    }

    public boolean isTestCompleted() {
        return testCompleted;
    }

    public boolean hasSpeedMeasurement() {
        return speedMeasurementAvailable;
    }

    public boolean isManualOverride() {
        return manualOverride;
    }

    public String getLastError() {
        return lastError;
    }
}
