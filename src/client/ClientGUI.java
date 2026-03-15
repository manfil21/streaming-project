package client;

import common.ProtocolUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;


public class ClientGUI extends JFrame {

    
    private JTextField hostField;
    private JTextField portField;
    private JButton connectButton;
    private JButton disconnectButton;
    private JCheckBox sslCheckBox;

    
    private JLabel speedLabel;
    private JButton speedTestButton;
    private JTextField manualSpeedField;
    private JButton setSpeedButton;
    private JProgressBar speedProgress;

    
    private JComboBox<String> formatCombo;
    private JButton requestListButton;
    private JList<String> videoList;
    private DefaultListModel<String> videoListModel;
    private JComboBox<String> protocolCombo;
    private JCheckBox autoProtocolCheck;
    private JButton playButton;
    private JButton stopButton;
    private JCheckBox recordCheck;

    
    private JTextArea logArea;
    private JLabel statusLabel;
    private JLabel bitrateLabel;

    private StreamingClient client;
    private final SimpleDateFormat dateFormat;

    public ClientGUI() {
        super("Streaming Video Client");
        this.dateFormat = new SimpleDateFormat("HH:mm:ss");
        initComponents();
    }

    private void initComponents() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                disconnect();
                dispose();
                System.exit(0);
            }
        });

        setSize(850, 700);
        setLocationRelativeTo(null);

        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        
        JPanel topPanel = new JPanel(new GridLayout(1, 2, 10, 0));

        
        JPanel connPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        connPanel.setBorder(new TitledBorder("Σύνδεση με Server"));

        connPanel.add(new JLabel("Host:"));
        hostField = new JTextField("127.0.0.1", 10);
        connPanel.add(hostField);

        connPanel.add(new JLabel("Port:"));
        portField = new JTextField(String.valueOf(ProtocolUtils.SERVER_CONTROL_PORT), 5);
        connPanel.add(portField);

        sslCheckBox = new JCheckBox("SSL/TLS", false);
        connPanel.add(sslCheckBox);

        connectButton = new JButton("Σύνδεση");
        connectButton.addActionListener(e -> connect());
        connPanel.add(connectButton);

        disconnectButton = new JButton("Αποσύνδεση");
        disconnectButton.setEnabled(false);
        disconnectButton.addActionListener(e -> disconnect());
        connPanel.add(disconnectButton);

        topPanel.add(connPanel);

        
        JPanel speedPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        speedPanel.setBorder(new TitledBorder("Speed Test"));

        speedTestButton = new JButton("Run Test");
        speedTestButton.setEnabled(false);
        speedTestButton.addActionListener(e -> runSpeedTest());
        speedPanel.add(speedTestButton);

        speedProgress = new JProgressBar();
        speedProgress.setPreferredSize(new Dimension(80, 20));
        speedPanel.add(speedProgress);

        speedLabel = new JLabel("-- Kbps");
        speedLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        speedPanel.add(speedLabel);

        speedPanel.add(new JLabel("  Manual:"));
        manualSpeedField = new JTextField("2100", 5);
        speedPanel.add(manualSpeedField);

        setSpeedButton = new JButton("Set");
        setSpeedButton.setEnabled(false);
        setSpeedButton.addActionListener(e -> setManualSpeed());
        speedPanel.add(setSpeedButton);

        topPanel.add(speedPanel);

        mainPanel.add(topPanel, BorderLayout.NORTH);

        
        JSplitPane centerSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        centerSplit.setResizeWeight(0.60);

        
        JPanel leftPanel = new JPanel(new BorderLayout(5, 5));

        
        JPanel formatPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        formatPanel.setBorder(new TitledBorder("Επιλογή Format"));

        formatCombo = new JComboBox<>(ProtocolUtils.FORMATS);
        formatPanel.add(formatCombo);

        requestListButton = new JButton("Λήψη Λίστας");
        requestListButton.setEnabled(false);
        requestListButton.addActionListener(e -> requestVideoList());
        formatPanel.add(requestListButton);

        leftPanel.add(formatPanel, BorderLayout.NORTH);

        
        videoListModel = new DefaultListModel<>();
        videoList = new JList<>(videoListModel);
        videoList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        videoList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                boolean canPlay =
                        videoList.getSelectedValue() != null &&
                        client != null &&
                        !stopButton.isEnabled();

                playButton.setEnabled(canPlay);
            }
        });

        JScrollPane videoScroll = new JScrollPane(videoList);
        videoScroll.setBorder(new TitledBorder("Διαθέσιμα Βίντεο"));
        leftPanel.add(videoScroll, BorderLayout.CENTER);

        
        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        controlPanel.setBorder(new TitledBorder("Αναπαραγωγή"));

        controlPanel.add(new JLabel("Πρωτόκολλο:"));

        protocolCombo = new JComboBox<>(new String[]{
                ProtocolUtils.PROTOCOL_TCP,
                ProtocolUtils.PROTOCOL_UDP,
                ProtocolUtils.PROTOCOL_RTP
        });
        protocolCombo.setEnabled(false);
        controlPanel.add(protocolCombo);

        autoProtocolCheck = new JCheckBox("Auto", true);
        autoProtocolCheck.addActionListener(e ->
                protocolCombo.setEnabled(!autoProtocolCheck.isSelected()));
        controlPanel.add(autoProtocolCheck);

        recordCheck = new JCheckBox("Εγγραφή", false);
        controlPanel.add(recordCheck);

        playButton = new JButton("▶ Play");
        playButton.setEnabled(false);
        playButton.setFont(new Font("SansSerif", Font.BOLD, 13));
        controlPanel.add(playButton);
        playButton.addActionListener(e -> startPlayback());

        stopButton = new JButton("■ Stop");
        stopButton.setEnabled(false);
        stopButton.setFont(new Font("SansSerif", Font.BOLD, 13));
        controlPanel.add(stopButton);
        stopButton.addActionListener(e -> stopPlayback());

        leftPanel.add(controlPanel, BorderLayout.SOUTH);

        centerSplit.setLeftComponent(leftPanel);

        
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        logArea.setBackground(new Color(30, 30, 30));
        logArea.setForeground(new Color(0, 255, 0));

        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(new TitledBorder("Log"));

        centerSplit.setRightComponent(logScroll);
        mainPanel.add(centerSplit, BorderLayout.CENTER);

        // ===== Bottom: Status =====
        JPanel statusPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 5));
        statusPanel.setBorder(BorderFactory.createEtchedBorder());

        statusLabel = new JLabel("Κατάσταση: Αποσυνδεμένος");
        statusLabel.setForeground(Color.RED);
        statusPanel.add(statusLabel);

        bitrateLabel = new JLabel("Bitrate: --");
        statusPanel.add(bitrateLabel);

        mainPanel.add(statusPanel, BorderLayout.SOUTH);

        setContentPane(mainPanel);
    }

    

    private void connect() {
        String host = hostField.getText().trim();
        int port;

        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            appendLog("Μη έγκυρο port!");
            return;
        }

        client = new StreamingClient(host, port, sslCheckBox.isSelected(), this);

        connectButton.setEnabled(false);
        disconnectButton.setEnabled(true);
        speedTestButton.setEnabled(true);
        setSpeedButton.setEnabled(true);
        requestListButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(false);

        videoListModel.clear();
        speedLabel.setText("-- Kbps");
        bitrateLabel.setText("Bitrate: --");

        statusLabel.setText("Κατάσταση: Έτοιμος για speed test");
        statusLabel.setForeground(new Color(255, 140, 0));

        appendLog("Ρύθμιση σύνδεσης για " + host + ":" + port + ".");
        appendLog("Σύμφωνα με την εκφώνηση, θα εκτελεστεί αυτόματα 5-second download test.");

        runSpeedTest();
    }

    private void disconnect() {
        if (client != null) {
            client.disconnect();
            client = null;
        }

        connectButton.setEnabled(true);
        disconnectButton.setEnabled(false);
        speedTestButton.setEnabled(false);
        setSpeedButton.setEnabled(false);
        requestListButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(false);

        speedProgress.setIndeterminate(false);
        speedLabel.setText("-- Kbps");
        bitrateLabel.setText("Bitrate: --");
        videoListModel.clear();

        statusLabel.setText("Κατάσταση: Αποσυνδεμένος");
        statusLabel.setForeground(Color.RED);

        appendLog("Αποσυνδέθηκε.");
    }

    private void runSpeedTest() {
        if (client == null) {
            return;
        }

        speedTestButton.setEnabled(false);
        requestListButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(false);

        speedProgress.setIndeterminate(true);
        appendLog("Εκτέλεση speed test (5 sec)...");

        new Thread(() -> {
            boolean success = client.runSpeedTest();
            double speed = client.getDownloadSpeedKbps();
            String error = client.getLastSpeedTestError();

            SwingUtilities.invokeLater(() -> {
                speedProgress.setIndeterminate(false);
                speedTestButton.setEnabled(true);

                if (success) {
                    speedLabel.setText(String.format("%.0f Kbps (%.2f Mbps)", speed, speed / 1000.0));
                    requestListButton.setEnabled(true);

                    statusLabel.setText("Κατάσταση: Έτοιμος για αίτημα");
                    statusLabel.setForeground(new Color(76, 175, 80));

                    appendLog("Speed test επιτυχές: " + String.format("%.0f", speed) + " Kbps");
                } else {
                    speedLabel.setText("Αποτυχία test");

                    statusLabel.setText("Κατάσταση: Απαιτείται bandwidth");
                    statusLabel.setForeground(new Color(255, 140, 0));

                    appendLog("Το speed test απέτυχε.");
                    if (error != null && !error.trim().isEmpty()) {
                        appendLog(error);
                    }
                    appendLog("Ορίστε χειροκίνητα bandwidth και πατήστε Set.");
                }
            });
        }).start();
    }

    private void setManualSpeed() {
        try {
            double speed = Double.parseDouble(manualSpeedField.getText().trim());

            if (speed <= 0) {
                appendLog("Το manual speed πρέπει να είναι θετικός αριθμός.");
                return;
            }

            if (client != null) {
                client.setManualSpeed(speed);
                speedLabel.setText(String.format("%.0f Kbps (manual)", speed));
                requestListButton.setEnabled(true);

                statusLabel.setText("Κατάσταση: Έτοιμος για αίτημα");
                statusLabel.setForeground(new Color(76, 175, 80));

                appendLog("Manual speed: " + String.format("%.0f", speed) + " Kbps");
            }

        } catch (NumberFormatException e) {
            appendLog("Μη έγκυρη τιμή speed!");
        }
    }

    private void requestVideoList() {
        if (client == null) {
            return;
        }

        String format = (String) formatCombo.getSelectedItem();
        appendLog("Αίτημα λίστας βίντεο (format: " + format + ")...");

        requestListButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(false);

        new Thread(() -> {
            List<String> videos = client.requestVideoList(format);

            SwingUtilities.invokeLater(() -> {
                videoListModel.clear();

                if (videos == null || videos.isEmpty()) {
                    appendLog("Δεν βρέθηκαν κατάλληλα βίντεο.");
                    statusLabel.setText("Κατάσταση: Χωρίς διαθέσιμα βίντεο");
                    statusLabel.setForeground(Color.ORANGE);
                } else {
                    for (String video : videos) {
                        videoListModel.addElement(video);
                    }

                    appendLog("Λήφθηκαν " + videos.size() + " βίντεο.");
                    appendLog("Επιλέξτε βίντεο και μετά πατήστε Play.");

                    statusLabel.setText("Κατάσταση: Έτοιμος για αναπαραγωγή");
                    statusLabel.setForeground(new Color(76, 175, 80));
                }

                requestListButton.setEnabled(true);
            });
        }).start();
    }

    private void startPlayback() {
        if (client == null) {
            appendLog("Δεν υπάρχει ενεργός client.");
            return;
        }

        String selected = videoList.getSelectedValue();
        if (selected == null) {
            appendLog("Παρακαλώ επιλέξτε βίντεο!");
            return;
        }

        String protocol;
        if (autoProtocolCheck.isSelected()) {
            String[] parts = selected.split("-");
            String resPart = parts[parts.length - 1];
            String resolution = resPart.split("\\.")[0];
            protocol = ProtocolUtils.getDefaultProtocol(resolution);
            appendLog("Αυτόματο πρωτόκολλο: " + protocol + " (βάσει " + resolution + ")");
        } else {
            protocol = (String) protocolCombo.getSelectedItem();
        }

        boolean record = recordCheck.isSelected();

        appendLog("Εκκίνηση αναπαραγωγής: " + selected + " via " + protocol);

        playButton.setEnabled(false);
        stopButton.setEnabled(true);

        new Thread(() -> {
            boolean success = client.startStreaming(selected, protocol, record);

            if (!success) {
                SwingUtilities.invokeLater(() -> {
                    appendLog("Αποτυχία εκκίνησης streaming!");
                    onStreamingSessionEnded();
                });
            }
        }).start();
    }

    private void stopPlayback() {
        if (client != null) {
            client.stopStreaming();
        }
    }

    

    public void appendLog(String message) {
        SwingUtilities.invokeLater(() -> {
            String timestamp = dateFormat.format(new Date());
            logArea.append("[" + timestamp + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    public void updateStatus(String status) {
        SwingUtilities.invokeLater(() -> statusLabel.setText("Κατάσταση: " + status));
    }

    public void updateBitrate(String bitrate) {
        SwingUtilities.invokeLater(() -> bitrateLabel.setText("Bitrate: " + bitrate));
    }

    public void onStreamingSessionEnded() {
        SwingUtilities.invokeLater(() -> {
            playButton.setEnabled(false);
            stopButton.setEnabled(false);
            bitrateLabel.setText("Bitrate: --");

            statusLabel.setText("Κατάσταση: Απαιτείται νέα λίστα");
            statusLabel.setForeground(Color.ORANGE);

            appendLog("Για νέο βίντεο απαιτείται νέο αίτημα λίστας.");
        });
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            
        }

        SwingUtilities.invokeLater(() -> {
            ClientGUI gui = new ClientGUI();
            gui.setVisible(true);
        });
    }
}
