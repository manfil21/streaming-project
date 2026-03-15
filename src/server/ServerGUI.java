package server;

import common.ProtocolUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.SimpleDateFormat;
import java.util.Date;


public class ServerGUI extends JFrame {
    private JTextArea logArea;
    private JLabel statusLabel;
    private JLabel clientsLabel;
    private JLabel videosLabel;
    private JButton startButton;
    private JButton stopButton;
    private JList<String> videoList;
    private DefaultListModel<String> videoListModel;
    private JList<String> clientList;
    private DefaultListModel<String> clientListModel;
    private JTextField portField;
    private JTextField videosDirField;
    private JCheckBox sslCheckBox;

    private StreamingServer server;
    private SimpleDateFormat dateFormat;

    public ServerGUI() {
        super("Streaming Video Server");
        dateFormat = new SimpleDateFormat("HH:mm:ss");
        initComponents();
    }

    private void initComponents() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopServer();
                dispose();
                System.exit(0);
            }
        });

        setSize(900, 650);
        setLocationRelativeTo(null);

        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        topPanel.setBorder(new TitledBorder("Ρυθμίσεις Server"));

        topPanel.add(new JLabel("Port:"));
        portField = new JTextField(String.valueOf(ProtocolUtils.SERVER_CONTROL_PORT), 6);
        topPanel.add(portField);

        topPanel.add(new JLabel("Videos Dir:"));
        videosDirField = new JTextField("videos", 15);
        topPanel.add(videosDirField);

        sslCheckBox = new JCheckBox("SSL/TLS", false);
        topPanel.add(sslCheckBox);

        startButton = new JButton("Εκκίνηση");
        startButton.setBackground(new Color(76, 175, 80));
        startButton.setForeground(Color.WHITE);
        startButton.addActionListener(e -> startServer());
        topPanel.add(startButton);

        stopButton = new JButton("Τερματισμός");
        stopButton.setBackground(new Color(244, 67, 54));
        stopButton.setForeground(Color.WHITE);
        stopButton.setEnabled(false);
        stopButton.addActionListener(e -> stopServer());
        topPanel.add(stopButton);

        mainPanel.add(topPanel, BorderLayout.NORTH);

        
        JSplitPane centerSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        centerSplit.setResizeWeight(0.4);

        
        JPanel leftPanel = new JPanel(new GridLayout(2, 1, 5, 5));

        
        videoListModel = new DefaultListModel<>();
        videoList = new JList<>(videoListModel);
        JScrollPane videoScroll = new JScrollPane(videoList);
        videoScroll.setBorder(new TitledBorder("Διαθέσιμα Βίντεο"));
        leftPanel.add(videoScroll);

        
        clientListModel = new DefaultListModel<>();
        clientList = new JList<>(clientListModel);
        JScrollPane clientScroll = new JScrollPane(clientList);
        clientScroll.setBorder(new TitledBorder("Συνδεδεμένοι Clients"));
        leftPanel.add(clientScroll);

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

        
        JPanel statusPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 5));
        statusPanel.setBorder(BorderFactory.createEtchedBorder());

        statusLabel = new JLabel("Κατάσταση: Σταματημένος");
        statusLabel.setForeground(Color.RED);
        statusPanel.add(statusLabel);

        clientsLabel = new JLabel("Clients: 0");
        statusPanel.add(clientsLabel);

        videosLabel = new JLabel("Βίντεο: 0");
        statusPanel.add(videosLabel);

        mainPanel.add(statusPanel, BorderLayout.SOUTH);

        setContentPane(mainPanel);
    }

    
    private void startServer() {
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this,
                    "Μη έγκυρο port!", "Σφάλμα", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String videosDir = videosDirField.getText().trim();
        boolean useSSL = sslCheckBox.isSelected();

        appendLog("Εκκίνηση server στο port " + port + "...");
        statusLabel.setText("Κατάσταση: Εκκίνηση...");
        statusLabel.setForeground(new Color(255, 140, 0));

        
        Thread serverThread = new Thread(() -> {
            try {
                server = new StreamingServer(port, videosDir, useSSL, this);
                server.start();
            } catch (Exception e) {
                appendLog("ΣΦΑΛΜΑ: " + e.getMessage());
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Κατάσταση: Σφάλμα");
                    statusLabel.setForeground(Color.RED);
                    startButton.setEnabled(true);
                    stopButton.setEnabled(false);
                });
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        portField.setEnabled(false);
        videosDirField.setEnabled(false);
    }

    
    private void stopServer() {
        if (server != null) {
            server.stop();
            server = null;
        }
        appendLog("Server σταμάτησε.");
        startButton.setEnabled(true);
        stopButton.setEnabled(false);
        portField.setEnabled(true);
        videosDirField.setEnabled(true);
        statusLabel.setText("Κατάσταση: Σταματημένος");
        statusLabel.setForeground(Color.RED);
    }

    
    public void appendLog(String message) {
        SwingUtilities.invokeLater(() -> {
            String timestamp = dateFormat.format(new Date());
            logArea.append("[" + timestamp + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    
    public void updateVideoList(java.util.List<String> videos) {
        SwingUtilities.invokeLater(() -> {
            videoListModel.clear();
            for (String v : videos) {
                videoListModel.addElement(v);
            }
            videosLabel.setText("Βίντεο: " + videos.size());
        });
    }

    
    public void updateClientInfo(String info) {
        SwingUtilities.invokeLater(() -> {
            clientListModel.addElement(info);
            clientsLabel.setText("Clients: " + clientListModel.size());
        });
    }

    
    public void removeClient(String info) {
        SwingUtilities.invokeLater(() -> {
            clientListModel.removeElement(info);
            clientsLabel.setText("Clients: " + clientListModel.size());
        });
    }

    public void setServerReady() {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText("Κατάσταση: Ενεργός");
            statusLabel.setForeground(new Color(76, 175, 80));
        });
    }

    
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            
        }

        SwingUtilities.invokeLater(() -> {
            ServerGUI gui = new ServerGUI();
            gui.setVisible(true);
        });
    }
}
