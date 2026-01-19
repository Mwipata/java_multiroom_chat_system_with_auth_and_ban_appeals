package chatclient_v002;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

import java.util.List; 

public class ChatClient_v002 extends JFrame {
    



    private static final String HOST = "localhost";
    private static final int PORT = 5000;
    
    // Network
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Thread listenerThread;
    
    // GUI Components
    private JTextPane chatPane;
    private StyledDocument chatDocument;
    private JTextField messageField;
    private JButton sendButton;
    private JLabel statusLabel;
    private JLabel roomLabel;
    private JLabel userNameLabel;
    private JLabel userIdLabel;
    private JButton roomsButton;
    private JButton onlineButton;
    private JButton createRoomButton;
    private JButton logoutButton;
    private JButton reconnectButton;
    private JComboBox<String> statusCombo;
    private JPanel userListPanel;
    private List<String> availableRooms; // Explicit java.util.List
    private String role = "USER"; // Track user role
    
    // User Data
    private String userName;
    private String userId;
    private String currentRoom = "general";
    private String currentStatus = "Online";
    private boolean isConnected = false;
    private String storedPassword = "";
    private javax.swing.Timer reconnectTimer;
    
    // Colors
    private Color primaryColor = new Color(54, 57, 63);
    private Color secondaryColor = new Color(47, 49, 54);
    private Color accentColor = new Color(88, 177, 255);      // Bright Sky Blue
    private Color successColor = new Color(46, 213, 115);     // Bright Emerald Green
    private Color dangerColor = new Color(255, 71, 87);       // Bright Red
    private Color textColor = Color.WHITE;
    private Color orangeColor = new Color(255, 177, 66);      // Bright Orange
    private Color yellowColor = new Color(255, 195, 18);      // Bright Gold
    private Color purpleColor = new Color(162, 155, 254);     // Bright Purple
    private Color tealColor = new Color(85, 239, 196);        // Bright Teal
    
    // Chat message colors
    private Color[] messageColors = {
        new Color(88, 177, 255),   // Bright Sky Blue
        new Color(46, 213, 115),   // Bright Emerald Green
        new Color(255, 177, 66),   // Bright Orange
        new Color(255, 195, 18),   // Bright Gold
        new Color(255, 121, 198),  // Bright Pink
        new Color(85, 239, 196),   // Bright Teal
        new Color(255, 71, 87),    // Bright Red
        new Color(162, 155, 254)   // Bright Purple
    };
    
    private Map<String, Color> userColors = new HashMap<>();
    private Random random = new Random();
    
    public ChatClient_v002() {
        setTitle("Advanced Chat System");
        setSize(1200, 800);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        
        availableRooms = new ArrayList<>();
        initializeDefaultRooms();
        
        initializeGUI();
    }
    
    private void initializeDefaultRooms() {
        availableRooms.add("general");
        availableRooms.add("gaming");
        availableRooms.add("support");
        availableRooms.add("random");
        availableRooms.add("music");
        availableRooms.add("tech");
    }
    
    private void initializeGUI() {
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(primaryColor);
        
        JPanel headerPanel = createHeaderPanel();
        add(headerPanel, BorderLayout.NORTH);
        
        JPanel leftPanel = createLeftPanel();
        add(leftPanel, BorderLayout.WEST);
        
        JPanel centerPanel = createCenterPanel();
        add(centerPanel, BorderLayout.CENTER);
        
        JPanel bottomPanel = createBottomPanel();
        add(bottomPanel, BorderLayout.SOUTH);
    }
    
    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        panel.setBackground(secondaryColor);
        panel.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        
        JLabel titleLabel = new JLabel("Not Logged In");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 32));
        titleLabel.setForeground(textColor);
        
        // Store reference to title label so we can update it
        userNameLabel = titleLabel;
        
        roomLabel = new JLabel("Room: " + currentRoom);
        roomLabel.setFont(new Font("Monospaced", Font.BOLD, 20));
        roomLabel.setForeground(accentColor);
        
        statusLabel = new JLabel("*Disconnected*");
        statusLabel.setFont(new Font("Monospaced", Font.BOLD, 18));
        statusLabel.setForeground(dangerColor);
        
        JPanel leftSection = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        leftSection.setBackground(secondaryColor);
        leftSection.add(titleLabel);
        leftSection.add(roomLabel);
        
        panel.add(leftSection, BorderLayout.WEST);
        panel.add(statusLabel, BorderLayout.EAST);
        
        return panel;
    }
    
    private JPanel createLeftPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBackground(secondaryColor);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.setPreferredSize(new Dimension(280, 0));
        
        JPanel userInfoPanel = new JPanel();
        userInfoPanel.setLayout(new BoxLayout(userInfoPanel, BoxLayout.Y_AXIS));
        userInfoPanel.setBackground(primaryColor);
        userInfoPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(accentColor, 2),
            BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));
        
        JLabel userDisplayLabel = new JLabel("*Not logged in*");
        userDisplayLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        userDisplayLabel.setForeground(textColor);
        userDisplayLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        userIdLabel = new JLabel("ID: ---");
        userIdLabel.setFont(new Font("Monospaced", Font.PLAIN, 18));
        userIdLabel.setForeground(new Color(185, 187, 190));
        userIdLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JLabel roleLabel = new JLabel("Role: ---");
        roleLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        roleLabel.setForeground(new Color(185, 187, 190));
        roleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JPanel statusPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 5));
        statusPanel.setBackground(primaryColor);
        
        JLabel statusLabelSmall = new JLabel("Status:");
        statusLabelSmall.setFont(new Font("Monospaced", Font.BOLD, 16));
        statusLabelSmall.setForeground(textColor);
        
        String[] statuses = {"*Online*", "*Away*", "*Busy*", "*Invisible*"};
        statusCombo = new JComboBox<>(statuses);
        statusCombo.setFont(new Font("Monospaced", Font.BOLD, 14));
        statusCombo.addActionListener(e -> {
            if (isConnected) {
                String selected = (String) statusCombo.getSelectedItem();
                currentStatus = selected;
                sendCommand("/status " + selected);
            }
        });
        
        statusPanel.add(statusLabelSmall);
        statusPanel.add(statusCombo);
        
        // Reconnect button (hidden by default)
        reconnectButton = createStyledButton(" RECONNECT", successColor);
        reconnectButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        reconnectButton.setMaximumSize(new Dimension(200, 40));
        reconnectButton.addActionListener(e -> attemptReconnect());
        reconnectButton.setVisible(false);
        
        // Logout button
        logoutButton = createStyledButton("LOGOUT", dangerColor);
        logoutButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoutButton.setMaximumSize(new Dimension(200, 40));
        logoutButton.addActionListener(e -> logout());
        logoutButton.setEnabled(false);
        
        userInfoPanel.add(userDisplayLabel);
        userInfoPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        userInfoPanel.add(userIdLabel);
        userInfoPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        userInfoPanel.add(roleLabel);
        userInfoPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        userInfoPanel.add(statusPanel);
        userInfoPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        userInfoPanel.add(reconnectButton);
        userInfoPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        userInfoPanel.add(logoutButton);
        
        JPanel buttonsPanel = new JPanel();
        buttonsPanel.setLayout(new GridLayout(5, 1, 5, 10));
        buttonsPanel.setBackground(secondaryColor);
        buttonsPanel.setBorder(BorderFactory.createEmptyBorder(15, 0, 0, 0));
        
        roomsButton = createStyledButton("View Rooms", accentColor);
        roomsButton.addActionListener(e -> showRoomsDialog());
        
        createRoomButton = createStyledButton("Create Room", successColor);
        createRoomButton.addActionListener(e -> showCreateRoomDialog());
        
        JButton inviteButton = createStyledButton("Invite User", orangeColor);
        inviteButton.addActionListener(e -> showInviteDialog());
        
        onlineButton = createStyledButton("Online Users", tealColor);
        onlineButton.addActionListener(e -> showOnlineUsers());
        
        JButton helpButton = createStyledButton("Help", yellowColor);
        helpButton.addActionListener(e -> showHelpDialog());
        
        buttonsPanel.add(roomsButton);
        buttonsPanel.add(createRoomButton);
        buttonsPanel.add(inviteButton);
        buttonsPanel.add(onlineButton);
        buttonsPanel.add(helpButton);
        
        JLabel onlineLabel = new JLabel("Online Users");
        onlineLabel.setFont(new Font("Monospaced", Font.BOLD, 18));
        onlineLabel.setForeground(textColor);
        onlineLabel.setBorder(BorderFactory.createEmptyBorder(10, 5, 10, 5));
        
        userListPanel = new JPanel();
        userListPanel.setLayout(new BoxLayout(userListPanel, BoxLayout.Y_AXIS));
        userListPanel.setBackground(primaryColor);
        
        JScrollPane userScrollPane = new JScrollPane(userListPanel);
        userScrollPane.setBackground(primaryColor);
        userScrollPane.setBorder(BorderFactory.createLineBorder(accentColor, 1));
        userScrollPane.setPreferredSize(new Dimension(250, 150));
        
        panel.add(userInfoPanel, BorderLayout.NORTH);
        panel.add(buttonsPanel, BorderLayout.CENTER);
        
        JPanel bottomSection = new JPanel(new BorderLayout());
        bottomSection.setBackground(secondaryColor);
        bottomSection.add(onlineLabel, BorderLayout.NORTH);
        bottomSection.add(userScrollPane, BorderLayout.CENTER);
        
        panel.add(bottomSection, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createCenterPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBackground(primaryColor);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        chatPane = new JTextPane();
        chatPane.setEditable(false);
        chatPane.setFont(new Font("Monospaced", Font.PLAIN, 16));
        chatPane.setBackground(primaryColor);
        chatPane.setForeground(textColor);
        chatPane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        chatDocument = chatPane.getStyledDocument();
        
        JScrollPane scrollPane = new JScrollPane(chatPane);
        scrollPane.setBorder(BorderFactory.createLineBorder(accentColor, 2));
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        panel.setBackground(secondaryColor);
        panel.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        
        messageField = new JTextField();
        messageField.setFont(new Font("Monospaced", Font.PLAIN, 18));
        messageField.setBackground(primaryColor);
        messageField.setForeground(textColor);
        messageField.setCaretColor(textColor);
        messageField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(accentColor, 2),
            BorderFactory.createEmptyBorder(10, 15, 10, 15)
        ));
        
        messageField.addActionListener(e -> sendMessage());
        
        sendButton = createStyledButton("SEND", accentColor);
        sendButton.setPreferredSize(new Dimension(150, 50));
        sendButton.setFont(new Font("Monospaced", Font.BOLD, 18));
        sendButton.addActionListener(e -> sendMessage());
        
        panel.add(messageField, BorderLayout.CENTER);
        panel.add(sendButton, BorderLayout.EAST);
        
        return panel;
    }
    
    private JButton createStyledButton(String text, Color color) {
        JButton button = new JButton(text);
        button.setFont(new Font("Monospaced", Font.BOLD, 18));
        button.setBackground(color);
        button.setForeground(Color.BLACK);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(0, 50));
        button.setOpaque(true);
        
        button.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                button.setBackground(color.brighter());
            }
            public void mouseExited(MouseEvent e) {
                button.setBackground(color);
            }
        });
        
        return button;
    }
    
    private void attemptReconnect() {
        if (userId != null && !storedPassword.isEmpty()) {
            showReconnectDialog();
        } else {
            JOptionPane.showMessageDialog(this,
                "*Cannot reconnect. Please login again.*",
                "*Reconnect Failed*",
                JOptionPane.WARNING_MESSAGE);
            showLoginOrSignupDialog();
        }
    }
    
    private void showReconnectDialog() {
        JDialog reconnectDialog = new JDialog(this, "Reconnecting...", true);
        reconnectDialog.setSize(400, 200);
        reconnectDialog.setLocationRelativeTo(this);
        reconnectDialog.setLayout(new BorderLayout());
        reconnectDialog.getContentPane().setBackground(primaryColor);
        
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(primaryColor);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JLabel titleLabel = new JLabel("Attempting to Reconnect");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 20));
        titleLabel.setForeground(textColor);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JLabel infoLabel = new JLabel("User: " + userName + " (#" + userId + ")");
        infoLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        infoLabel.setForeground(accentColor);
        infoLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setMaximumSize(new Dimension(300, 20));
        
        contentPanel.add(titleLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        contentPanel.add(infoLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        contentPanel.add(progressBar);
        
        reconnectDialog.add(contentPanel, BorderLayout.CENTER);
        
        // Start reconnect attempt in background
        new Thread(() -> {
            try {
                Thread.sleep(1000); // Show dialog for 1 second
                
                SwingUtilities.invokeLater(() -> {
                    reconnectDialog.dispose();
                    
                    if (connectToServerForLogin(storedPassword, true)) {
                        JOptionPane.showMessageDialog(this,
                            "*Successfully reconnected as " + userName + "!",
                            "Reconnected",
                            JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(this,
                            "Reconnect failed. Please check your account status.",
                            "Reconnect Failed",
                            JOptionPane.ERROR_MESSAGE);
                        showLoginOrSignupDialog();
                    }
                });
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
        
        reconnectDialog.setVisible(true);
    }
    
    private void logout() {
        int confirm = JOptionPane.showConfirmDialog(this,
            "Are you sure you want to logout?",
            "Confirm Logout",
            JOptionPane.YES_NO_OPTION);
            
        if (confirm == JOptionPane.YES_OPTION) {
            disconnect();
            clearChat();
            userNameLabel.setText("Not Logged In");
            userIdLabel.setText("ID: ---");
            statusLabel.setText("Disconnected");
            statusLabel.setForeground(dangerColor);
            logoutButton.setEnabled(false);
            reconnectButton.setVisible(false);
            isConnected = false;
            role = "USER";
            storedPassword = "";
            
            appendToChat("You have been logged out.\n", Color.RED);
            
            javax.swing.Timer timer = new javax.swing.Timer(500, new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    showLoginOrSignupDialog();
                }
            });
            timer.setRepeats(false);
            timer.start();
        }
    }
    
    private void disconnect() {
        try {
            if (out != null) {
                out.println("/quit");
                out.close();
            }
            if (in != null) in.close();
            if (socket != null && !socket.isClosed()) socket.close();
            if (listenerThread != null) listenerThread.interrupt();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    private void clearChat() {
        try {
            chatDocument.remove(0, chatDocument.getLength());
        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }
    
    private boolean connectToServerForLogin(String password, boolean isReconnect) {
        try {
            socket = new Socket(HOST, PORT);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            
            String line;
            while ((line = in.readLine()) != null) {
                if (line.equals("SUBMIT_AUTH_TYPE")) {
                    out.println("LOGIN");
                } else if (line.equals("SUBMIT_ID")) {
                    out.println(userId);
                } else if (line.equals("SUBMIT_PASSWORD")) {
                    out.println(password);
                } else if (line.startsWith("LOGIN_SUCCESS")) {
                    String[] parts = line.split(" ", 2);
                    if (parts.length > 1) userName = parts[1];
                    startMessageListener();
                    
                    // Hide reconnect button
                    reconnectButton.setVisible(false);
                    
                    return true;
                }
                
                // --- PROFESSIONAL APPEAL HANDLING WITH RECONNECT OPTION ---
                else if (line.equals("APPEAL_PENDING")) {
                    SwingUtilities.invokeLater(() -> {
                        int choice = JOptionPane.showConfirmDialog(ChatClient_v002.this,
                            "Your appeal is currently under review by an Administrator.\n\n" +
                            "Would you like to automatically check for status updates?",
                            "Appeal Pending Review",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE);
                        
                        if (choice == JOptionPane.YES_OPTION) {
                            // Store password for auto-reconnect
                            storedPassword = password;
                            startAutoReconnectCheck();
                        } else {
                            showLoginOrSignupDialog();
                        }
                    });
                    return false;
                }
                else if (line.equals("APPEAL_DECLINED")) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(ChatClient_v002.this,
                            "Your appeal was reviewed and DECLINED by the Administrator.\n" +
                            "You remain banned from this server.",
                            "Appeal Denied",
                            JOptionPane.ERROR_MESSAGE);
                        showLoginOrSignupDialog();
                    });
                    return false;
                }
                else if (line.equals("APPEAL_ACCEPTED")) {
                    SwingUtilities.invokeLater(() -> {
                        if (isReconnect) {
                            JOptionPane.showMessageDialog(ChatClient_v002.this,
                                "Great news! Your appeal was ACCEPTED!\n" +
                                "Reconnecting now...",
                                "Appeal Accepted",
                                JOptionPane.INFORMATION_MESSAGE);
                        } else {
                            JOptionPane.showMessageDialog(ChatClient_v002.this,
                                "Congratulations! Your appeal was APPROVED.\n" +
                                "Your account has been restored.\n" +
                                "Click OK to proceed with login.",
                                "Account Restored",
                                JOptionPane.INFORMATION_MESSAGE);
                        }
                    });
                    // Server will continue to password check automatically
                    // Do NOT return false here
                }
                else if (line.equals("ERROR_BANNED")) {
                    // Show appeal dialog with reconnect option
                    SwingUtilities.invokeLater(() -> {
                        showAppealDialogWithReconnect(password);
                    });
                    return false;
                }
                else if (line.startsWith("ERROR_TEMP_BANNED")) {
                    String[] parts = line.split(" ");
                    if (parts.length > 1) {
                        try {
                            int minutes = Integer.parseInt(parts[1]);
                            SwingUtilities.invokeLater(() -> {
                                int choice = JOptionPane.showConfirmDialog(ChatClient_v002.this,
                                    "Your account is temporarily banned.\n" +
                                    "Time remaining: " + minutes + " minutes.\n\n" +
                                    "Would you like to be notified when the ban expires?",
                                    "Temporary Ban",
                                    JOptionPane.YES_NO_OPTION,
                                    JOptionPane.WARNING_MESSAGE);
                                
                                if (choice == JOptionPane.YES_OPTION) {
                                    storedPassword = password;
                                    scheduleTempBanCheck(minutes);
                                } else {
                                    showLoginOrSignupDialog();
                                }
                            });
                        } catch (NumberFormatException e) {
                            SwingUtilities.invokeLater(() -> {
                                JOptionPane.showMessageDialog(ChatClient_v002.this,
                                    "*Your account is temporarily banned.*\n" +
                                    "*Please try again later.*",
                                    "*Temporary Ban*",
                                    JOptionPane.WARNING_MESSAGE);
                                showLoginOrSignupDialog();
                            });
                        }
                    }
                    return false;
                }
                else if (line.equals("ERROR_IP_BANNED")) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(ChatClient_v002.this,
                            "*Your IP address has been banned from this server.*\n" +
                            "*Contact the server administrator for assistance.*",
                            "*IP Banned*",
                            JOptionPane.ERROR_MESSAGE);
                        showLoginOrSignupDialog();
                    });
                    return false;
                }
                // ... handle other errors like normal ...
                else if (line.startsWith("ERROR") || line.contains("FAILED") || line.contains("ACCOUNT_NOT_FOUND")) {
                    final String errorMsg = line;
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(ChatClient_v002.this,
                            "*Login Failed: " + errorMsg + "*",
                            "*Login Error*",
                            JOptionPane.ERROR_MESSAGE);
                        showLoginOrSignupDialog();
                    });
                    return false;
                }
            }
        } catch (IOException e) {
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(ChatClient_v002.this,
                    "*Cannot connect to server. Make sure server is running on " + HOST + ":" + PORT + "*",
                    "*Connection Error*",
                    JOptionPane.ERROR_MESSAGE);
            });
        }
        return false;
    }
    
    private void showAppealDialogWithReconnect(String password) {
        int choice = JOptionPane.showConfirmDialog(ChatClient_v002.this,
            "* ACCOUNT SUSPENDED *\n\n" +
            "*Your account has been suspended from this server.*\n\n" +
            "*Would you like to submit an appeal to the Administrator?*",
            "*Account Suspended*",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.ERROR_MESSAGE);
        
        if (choice == JOptionPane.YES_OPTION) {
            // Store password for potential reconnect
            storedPassword = password;
            
            // Create a custom dialog for appeal with auto-reconnect option
            JPanel appealPanel = new JPanel(new BorderLayout(5, 5));
            appealPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            
            JTextArea reasonArea = new JTextArea(5, 30);
            reasonArea.setLineWrap(true);
            reasonArea.setWrapStyleWord(true);
            reasonArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
            
            JScrollPane scrollPane = new JScrollPane(reasonArea);
            
            JCheckBox autoReconnectCheckbox = new JCheckBox("*Auto-check for appeal decision (every 30 seconds)*");
            autoReconnectCheckbox.setSelected(true);
            autoReconnectCheckbox.setFont(new Font("Monospaced", Font.PLAIN, 12));
            autoReconnectCheckbox.setForeground(textColor);
            autoReconnectCheckbox.setBackground(primaryColor);
            
            JLabel instructionLabel = new JLabel(
                "<html><b>*Please explain why you should be unbanned:*</b><br>" +
                "*(Be polite and honest in your appeal)*</html>"
            );
            
            JPanel bottomPanel = new JPanel(new BorderLayout());
            bottomPanel.add(instructionLabel, BorderLayout.NORTH);
            bottomPanel.add(scrollPane, BorderLayout.CENTER);
            bottomPanel.add(autoReconnectCheckbox, BorderLayout.SOUTH);
            
            appealPanel.add(bottomPanel, BorderLayout.CENTER);
            
            int result = JOptionPane.showConfirmDialog(ChatClient_v002.this,
                appealPanel,
                "*Submit Appeal*",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
            
            if (result == JOptionPane.OK_OPTION && !reasonArea.getText().trim().isEmpty()) {
                String reason = reasonArea.getText().trim();
                
                try {
                    // Send appeal to server
                    out.println("SUBMIT_APPEAL");
                    out.println(userName != null ? userName : "User");
                    out.println(reason);
                    
                    // Wait for server response
                    String appealResult = in.readLine();
                    if ("APPEAL_SUBMITTED".equals(appealResult)) {
                        SwingUtilities.invokeLater(() -> {
                            if (autoReconnectCheckbox.isSelected()) {
                                JOptionPane.showMessageDialog(ChatClient_v002.this,
                                    "* APPEAL SUBMITTED SUCCESSFULLY! *\n\n" +
                                    "*The Administrator will review your appeal.*\n" +
                                    "*We'll check for updates every 30 seconds.*",
                                    "*Appeal Submitted*",
                                    JOptionPane.INFORMATION_MESSAGE);
                                
                                startAutoReconnectCheck();
                            } else {
                                JOptionPane.showMessageDialog(ChatClient_v002.this,
                                    "* APPEAL SUBMITTED SUCCESSFULLY! *\n\n" +
                                    "*The Administrator will review your appeal.*\n" +
                                    "*You can manually check back by clicking RECONNECT.*",
                                    "*Appeal Submitted*",
                                    JOptionPane.INFORMATION_MESSAGE);
                                
                                // Show reconnect button
                                reconnectButton.setVisible(true);
                            }
                        });
                    } else if ("APPEAL_ALREADY_EXISTS".equals(appealResult)) {
                        SwingUtilities.invokeLater(() -> {
                            int reconnectChoice = JOptionPane.showConfirmDialog(ChatClient_v002.this,
                                "*You already have a pending appeal.*\n" +
                                "*Would you like to automatically check for updates every 30 seconds?*",
                                "*Appeal Already Exists*",
                                JOptionPane.YES_NO_OPTION,
                                JOptionPane.WARNING_MESSAGE);
                            
                            if (reconnectChoice == JOptionPane.YES_OPTION) {
                                startAutoReconnectCheck();
                            } else {
                                reconnectButton.setVisible(true);
                            }
                        });
                    } else if ("APPEAL_INVALID".equals(appealResult)) {
                        SwingUtilities.invokeLater(() -> {
                            JOptionPane.showMessageDialog(ChatClient_v002.this,
                                "*Invalid appeal. Please provide a proper reason.*",
                                "*Error*",
                                JOptionPane.ERROR_MESSAGE);
                            showAppealDialogWithReconnect(password); // Retry
                        });
                    } else {
                        SwingUtilities.invokeLater(() -> {
                            JOptionPane.showMessageDialog(ChatClient_v002.this,
                                "*Failed to submit appeal. Please try again.*",
                                "*Error*",
                                JOptionPane.ERROR_MESSAGE);
                            showAppealDialogWithReconnect(password); // Retry
                        });
                    }
                } catch (IOException e) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(ChatClient_v002.this,
                            "*Connection error while submitting appeal.*",
                            "*Error*",
                            JOptionPane.ERROR_MESSAGE);
                    });
                }
            } else {
                out.println("CANCEL");
                reconnectButton.setVisible(true);
            }
        } else {
            out.println("CANCEL");
            showLoginOrSignupDialog();
        }
    }
    
    private void startAutoReconnectCheck() {
        // Stop any existing timer
        if (reconnectTimer != null && reconnectTimer.isRunning()) {
            reconnectTimer.stop();
        }
        
        reconnectTimer = new javax.swing.Timer(30000, new ActionListener() {
            private int attempts = 0;
            
            @Override
            public void actionPerformed(ActionEvent e) {
                attempts++;
                if (attempts > 20) { // Stop after 10 minutes
                    reconnectTimer.stop();
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(ChatClient_v002.this,
                            "*Stopped automatic checking after 10 minutes.*\n" +
                            "*You can manually check by clicking RECONNECT.*",
                            "*Auto-check Stopped*",
                            JOptionPane.INFORMATION_MESSAGE);
                        reconnectButton.setVisible(true);
                    });
                    return;
                }
                
                // Try to reconnect
                new Thread(() -> {
                    try {
                        Socket tempSocket = new Socket(HOST, PORT);
                        PrintWriter tempOut = new PrintWriter(tempSocket.getOutputStream(), true);
                        BufferedReader tempIn = new BufferedReader(new InputStreamReader(tempSocket.getInputStream()));
                        
                        String line;
                        while ((line = tempIn.readLine()) != null) {
                            if (line.equals("SUBMIT_AUTH_TYPE")) {
                                tempOut.println("LOGIN");
                            } else if (line.equals("SUBMIT_ID")) {
                                tempOut.println(userId);
                            } else if (line.equals("SUBMIT_PASSWORD")) {
                                tempOut.println(storedPassword);
                            } else if (line.equals("APPEAL_ACCEPTED")) {
                                // Appeal accepted!
                                tempOut.close();
                                tempIn.close();
                                tempSocket.close();
                                
                                SwingUtilities.invokeLater(() -> {
                                    reconnectTimer.stop();
                                    JOptionPane.showMessageDialog(ChatClient_v002.this,
                                        "*Great news! Your appeal was ACCEPTED!*\n" +
                                        "*Reconnecting now...*",
                                        "*Appeal Accepted*",
                                        JOptionPane.INFORMATION_MESSAGE);
                                    
                                    // Reconnect properly
                                    connectToServerForLogin(storedPassword, true);
                                });
                                return;
                            } else if (line.equals("APPEAL_DECLINED")) {
                                // Appeal declined
                                tempOut.close();
                                tempIn.close();
                                tempSocket.close();
                                
                                SwingUtilities.invokeLater(() -> {
                                    reconnectTimer.stop();
                                    JOptionPane.showMessageDialog(ChatClient_v002.this,
                                        "*Your appeal was DECLINED by the Administrator.*",
                                        "*Appeal Denied*",
                                        JOptionPane.ERROR_MESSAGE);
                                    showLoginOrSignupDialog();
                                });
                                return;
                            } else if (line.startsWith("LOGIN_SUCCESS")) {
                                // Somehow got logged in (maybe admin unbanned manually)
                                tempOut.close();
                                tempIn.close();
                                tempSocket.close();
                                
                                SwingUtilities.invokeLater(() -> {
                                    reconnectTimer.stop();
                                    JOptionPane.showMessageDialog(ChatClient_v002.this,
                                        "*Account restored! Reconnecting...*",
                                        "*Success*",
                                        JOptionPane.INFORMATION_MESSAGE);
                                    
                                    connectToServerForLogin(storedPassword, true);
                                });
                                return;
                            } else if (line.equals("ERROR_BANNED") || line.equals("APPEAL_PENDING")) {
                                // Still banned or pending, continue checking
                                tempOut.close();
                                tempIn.close();
                                tempSocket.close();
                                break;
                            }
                        }
                    } catch (IOException ex) {
                        // Server might be down, continue checking
                    }
                }).start();
            }
        });
        
        reconnectTimer.start();
    }
    
    private void scheduleTempBanCheck(int minutes) {
        long checkTime = System.currentTimeMillis() + ((minutes + 1) * 60000);
        
        javax.swing.Timer tempBanTimer = new javax.swing.Timer((minutes + 1) * 60000, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(ChatClient_v002.this,
                        "*Your temporary ban should have expired.*\n" +
                        "*Click RECONNECT to try logging in again.*",
                        "*Ban Expired*",
                        JOptionPane.INFORMATION_MESSAGE);
                    
                    reconnectButton.setVisible(true);
                });
            }
        });
        
        tempBanTimer.setRepeats(false);
        tempBanTimer.start();
        
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(ChatClient_v002.this,
                "*We'll notify you when your temporary ban expires.*\n" +
                "*Estimated time: " + (minutes + 1) + " minutes.*",
                "*Notification Scheduled*",
                JOptionPane.INFORMATION_MESSAGE);
        });
    }
    
    private void startMessageListener() {
        listenerThread = new Thread(() -> {
            try {
                String message;
                while ((message = in.readLine()) != null) {
                    final String msg = message;
                    SwingUtilities.invokeLater(() -> {
                        processMessage(msg);
                        
                        // Check for new room notification
                        if (msg.contains("New room available:") || msg.contains("New room created:")) {
                            String[] parts = msg.split(":");
                            if (parts.length >= 2) {
                                String roomInfo = parts[1].trim();
                                String roomName = roomInfo.split(" ")[0].trim();
                                if (!availableRooms.contains(roomName)) {
                                    availableRooms.add(roomName);
                                }
                            }
                        }
                        
                        // Check for role updates
                        if (msg.contains("Your role is now:")) {
                            if (msg.contains("ADMIN")) {
                                role = "*ADMIN*";
                            } else if (msg.contains("MODERATOR")) {
                                role = "*MODERATOR*";
                            } else if (msg.contains("USER")) {
                                role = "*USER*";
                            }
                        }
                        
                        // Check for ban/unban notifications
                        if (msg.contains("BANNED_BY_ADMIN")) {
                            SwingUtilities.invokeLater(() -> {
                                storedPassword = ""; // Clear stored password
                                JOptionPane.showMessageDialog(ChatClient_v002.this,
                                    "*You have been banned from the server.*",
                                    "*Banned*",
                                    JOptionPane.ERROR_MESSAGE);
                                logout();
                            });
                        } else if (msg.contains("TEMP_BANNED")) {
                            String[] parts = msg.split(" ");
                            if (parts.length > 1) {
                                try {
                                    int minutes = Integer.parseInt(parts[1]);
                                    SwingUtilities.invokeLater(() -> {
                                        JOptionPane.showMessageDialog(ChatClient_v002.this,
                                            "*You have been temporarily banned for " + minutes + " minutes.*",
                                            "*Temporarily Banned*",
                                            JOptionPane.WARNING_MESSAGE);
                                        logout();
                                    });
                                } catch (NumberFormatException e) {
                                    // Ignore
                                }
                            }
                        } else if (msg.contains("KICKED_BY_ADMIN")) {
                            SwingUtilities.invokeLater(() -> {
                                JOptionPane.showMessageDialog(ChatClient_v002.this,
                                    "*You have been kicked from the server.*",
                                    "*Kicked*",
                                    JOptionPane.WARNING_MESSAGE);
                                logout();
                            });
                        }
                    });
                }
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("*Disconnected*");
                    statusLabel.setForeground(dangerColor);
                    isConnected = false;
                           // Show reconnect option if we were previously connected
             
                    if (userId != null && !storedPassword.isEmpty()) {
                        reconnectButton.setVisible(true);
                        appendToChat("\n>> *Connection lost. Click RECONNECT to try again.*\n", dangerColor);
                    } else {
                        appendToChat("\n>> *Connection lost. Server may have shut down.*\n", dangerColor);
                    }
                });
            }
        });
        listenerThread.start();
    }
    
    private void processMessage(String message) {
        // Extract username and assign color
        if (message.contains("[") && message.contains("]")) {
            int start = message.indexOf("[");
            int end = message.indexOf("]", start);
            if (end > start) {
                String userInfo = message.substring(start + 1, end);
                String username = userInfo.split("#")[0].trim();
                
                if (!userColors.containsKey(username)) {
                    userColors.put(username, messageColors[random.nextInt(messageColors.length)]);
                }
                
                Color userColor = userColors.get(username);
                appendToChat(message + "\n", userColor);
                return;
            }
        }
        
        // System messages
        if (message.startsWith(">>") || message.contains("SYSTEM")) {
            appendToChat(message + "\n", new Color(185, 187, 190));
        } else if (message.contains("joined") || message.contains("connected")) {
            appendToChat(message + "\n", successColor);
        } else if (message.contains("left") || message.contains("disconnect")) {
            appendToChat(message + "\n", dangerColor);
        } else if (message.contains("Private")) {
            appendToChat(message + "\n", new Color(255, 115, 255));
        } else {
            appendToChat(message + "\n", Color.WHITE);
        }
    }
    
    private void sendMessage() {
        String message = messageField.getText().trim();
        if (!message.isEmpty() && out != null) {
            out.println(message);
            
            if (!message.startsWith("/") && !message.startsWith("@")) {
                String timestamp = new SimpleDateFormat("[HH:mm:ss]").format(new Date());
                appendToChat(timestamp + " *You*: " + message + "\n", yellowColor);
            }
            
            messageField.setText("");
        }
    }
    
    private void sendCommand(String command) {
        if (out != null) {
            out.println(command);
        }
    }
    
    private void appendToChat(String message, Color color) {
        try {
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setForeground(attrs, color);
            StyleConstants.setFontFamily(attrs, "Monospaced");
            StyleConstants.setFontSize(attrs, 16);
            
            chatDocument.insertString(chatDocument.getLength(), message, attrs);
            chatPane.setCaretPosition(chatDocument.getLength());
        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }
    
    private void showRoomsDialog() {
        JDialog roomsDialog = new JDialog(this, "*Available Rooms*", true);
        roomsDialog.setSize(500, 400);
        roomsDialog.setLocationRelativeTo(this);
        roomsDialog.setLayout(new BorderLayout(10, 10));
        roomsDialog.getContentPane().setBackground(primaryColor);
        
        JPanel headerPanel = new JPanel();
        headerPanel.setBackground(secondaryColor);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        
        JLabel titleLabel = new JLabel("*Select a Room to Join*");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        titleLabel.setForeground(textColor);
        
        headerPanel.add(titleLabel);
        
        JPanel roomsListPanel = new JPanel();
        roomsListPanel.setLayout(new BoxLayout(roomsListPanel, BoxLayout.Y_AXIS));
        roomsListPanel.setBackground(primaryColor);
        roomsListPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        for (String roomName : availableRooms) {
            JPanel roomPanel = new JPanel(new BorderLayout(10, 0));
            roomPanel.setBackground(secondaryColor);
            roomPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accentColor, 1),
                BorderFactory.createEmptyBorder(10, 15, 10, 15)
            ));
            roomPanel.setMaximumSize(new Dimension(450, 60));
            
            JLabel roomLabelText = new JLabel(roomName);
            roomLabelText.setFont(new Font("Monospaced", Font.BOLD, 18));
            roomLabelText.setForeground(textColor);
            
            JButton joinButton = createStyledButton("*JOIN*", successColor);
            joinButton.setPreferredSize(new Dimension(100, 40));
            joinButton.addActionListener(e -> {
                sendCommand("/join " + roomName);
                currentRoom = roomName;
                roomLabel.setText("Room: " + currentRoom);
                appendToChat(">> *Joining room: " + roomName + "*\n", accentColor);
                roomsDialog.dispose();
            });
            
            roomPanel.add(roomLabelText, BorderLayout.WEST);
            roomPanel.add(joinButton, BorderLayout.EAST);
            
            roomsListPanel.add(roomPanel);
            roomsListPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        }
        
        JScrollPane scrollPane = new JScrollPane(roomsListPanel);
        scrollPane.setBackground(primaryColor);
        scrollPane.setBorder(null);
        
        JButton closeButton = createStyledButton("*CLOSE*", dangerColor);
        closeButton.setPreferredSize(new Dimension(150, 50));
        closeButton.addActionListener(e -> roomsDialog.dispose());
        
        JPanel bottomPanel = new JPanel();
        bottomPanel.setBackground(primaryColor);
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        bottomPanel.add(closeButton);
        
        roomsDialog.add(headerPanel, BorderLayout.NORTH);
        roomsDialog.add(scrollPane, BorderLayout.CENTER);
        roomsDialog.add(bottomPanel, BorderLayout.SOUTH);
        
        roomsDialog.setVisible(true);
    }

    private void showCreateRoomDialog() {
        JDialog createDialog = new JDialog(this, "*Create New Room*", true);
        createDialog.setSize(450, 350);
        createDialog.setLocationRelativeTo(this);
        createDialog.setLayout(new BorderLayout(10, 10));
        createDialog.getContentPane().setBackground(primaryColor);
        
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(primaryColor);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JLabel titleLabel = new JLabel("*Create a New Chat Room*");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 20));
        titleLabel.setForeground(textColor);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JLabel nameLabel = new JLabel("*Room Name:*");
        nameLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        nameLabel.setForeground(textColor);
        
        JTextField nameField = new JTextField();
        nameField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        nameField.setMaximumSize(new Dimension(400, 35));
        nameField.setBackground(secondaryColor);
        nameField.setForeground(textColor);
        nameField.setCaretColor(textColor);
        
        JLabel descLabel = new JLabel("*Description:*");
        descLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        descLabel.setForeground(textColor);
        
        JTextField descField = new JTextField();
        descField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        descField.setMaximumSize(new Dimension(400, 35));
        descField.setBackground(secondaryColor);
        descField.setForeground(textColor);
        descField.setCaretColor(textColor);
        
        JButton createButton = createStyledButton("*CREATE ROOM*", successColor);
        createButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        createButton.setMaximumSize(new Dimension(200, 45));
        createButton.addActionListener(e -> {
            String roomName = nameField.getText().trim().toLowerCase();
            String description = descField.getText().trim();
            
            if (!roomName.isEmpty()) {
                sendCommand("/createroom " + roomName + " " + description);
                if (!availableRooms.contains(roomName)) {
                    availableRooms.add(roomName);
                }
                appendToChat(">> *Creating room: " + roomName + "*\n", successColor);
                createDialog.dispose();
            } else {
                JOptionPane.showMessageDialog(createDialog,
                    "*Please enter a room name!*",
                    "*Error*",
                    JOptionPane.ERROR_MESSAGE);
            }
        });
        
        JButton cancelButton = createStyledButton("*CANCEL*", dangerColor);
        cancelButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        cancelButton.setMaximumSize(new Dimension(200, 45));
        cancelButton.addActionListener(e -> createDialog.dispose());
        
        contentPanel.add(titleLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        contentPanel.add(nameLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(nameField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        contentPanel.add(descLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(descField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 25)));
        contentPanel.add(createButton);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        contentPanel.add(cancelButton);
        
        createDialog.add(contentPanel, BorderLayout.CENTER);
        createDialog.setVisible(true);
    }

    private void showInviteDialog() {
        JDialog inviteDialog = new JDialog(this, "*Invite User*", true);
        inviteDialog.setSize(400, 300);
        inviteDialog.setLocationRelativeTo(this);
        inviteDialog.setLayout(new BorderLayout(10, 10));
        inviteDialog.getContentPane().setBackground(primaryColor);
        
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(primaryColor);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JLabel titleLabel = new JLabel("*Invite User to Room*");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 20));
        titleLabel.setForeground(textColor);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JLabel userIdLabelText = new JLabel("*User ID:*");
        userIdLabelText.setFont(new Font("Monospaced", Font.PLAIN, 16));
        userIdLabelText.setForeground(textColor);
        
        JTextField userIdField = new JTextField();
        userIdField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        userIdField.setMaximumSize(new Dimension(350, 35));
        userIdField.setBackground(secondaryColor);
        userIdField.setForeground(textColor);
        userIdField.setCaretColor(textColor);
        
        JLabel roomNameLabel = new JLabel("*Room Name:*");
        roomNameLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        roomNameLabel.setForeground(textColor);
        
        JComboBox<String> roomCombo = new JComboBox<>(availableRooms.toArray(new String[0]));
        roomCombo.setFont(new Font("Monospaced", Font.PLAIN, 16));
        roomCombo.setMaximumSize(new Dimension(350, 35));
        
        JButton inviteButton = createStyledButton("*SEND INVITE*", orangeColor);
        inviteButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        inviteButton.setMaximumSize(new Dimension(200, 45));
        inviteButton.addActionListener(e -> {
            String targetId = userIdField.getText().trim();
            String roomName = (String) roomCombo.getSelectedItem();
            
            if (!targetId.isEmpty() && roomName != null) {
                sendCommand("/invite " + targetId + " " + roomName);
                appendToChat(">> *Invitation sent to user #" + targetId + "*\n", orangeColor);
                inviteDialog.dispose();
            } else {
                JOptionPane.showMessageDialog(inviteDialog,
                    "*Please enter a user ID!*",
                    "*Error*",
                    JOptionPane.ERROR_MESSAGE);
            }
        });
        
        JButton cancelButton = createStyledButton("*CANCEL*", dangerColor);
        cancelButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        cancelButton.setMaximumSize(new Dimension(200, 45));
        cancelButton.addActionListener(e -> inviteDialog.dispose());
        
        contentPanel.add(titleLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        contentPanel.add(userIdLabelText);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(userIdField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        contentPanel.add(roomNameLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(roomCombo);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 25)));
        contentPanel.add(inviteButton);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        contentPanel.add(cancelButton);
        
        inviteDialog.add(contentPanel, BorderLayout.CENTER);
        inviteDialog.setVisible(true);
    }

    private void showOnlineUsers() {
        if (!isConnected) {
            JOptionPane.showMessageDialog(this,
                "*You must be connected to view online users!*",
                "*Not Connected*",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        sendCommand("/online");
        appendToChat(">> *Requesting online users list...*\n", tealColor);
    }

    private void showHelpDialog() {
        JDialog helpDialog = new JDialog(this, "*Help & Commands*", true);
        helpDialog.setSize(600, 500);
        helpDialog.setLocationRelativeTo(this);
        helpDialog.setLayout(new BorderLayout(10, 10));
        helpDialog.getContentPane().setBackground(primaryColor);
        
        JPanel headerPanel = new JPanel();
        headerPanel.setBackground(secondaryColor);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        
        JLabel titleLabel = new JLabel("*Available Commands*");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 24));
        titleLabel.setForeground(textColor);
        headerPanel.add(titleLabel);
        
        JTextArea helpText = new JTextArea();
        helpText.setEditable(false);
        helpText.setFont(new Font("Monospaced", Font.PLAIN, 14));
        helpText.setBackground(secondaryColor);
        helpText.setForeground(textColor);
        helpText.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        
        helpText.setText(
            "* GENERAL COMMANDS:\n" +
            "*******************************\n" +
            "/rooms              - View all available rooms\n" +
            "/join [room]        - Join a specific room\n" +
            "/createroom [name]  - Create a new chat room\n" +
            "/online             - See who's online in current room\n" +
            "/status [text]      - Update your status\n" +
            "/quit               - Disconnect from server\n\n" +
            "* MESSAGING:*\n" +
            "*******************************\n" +
            "@[userID] [message] - Send private message to user\n" +
            "/invite [id] [room] - Invite user to a room\n\n" +
            "* ADMIN COMMANDS:*\n" +
            "*******************************\n" +
            "/kick [userID]      - Kick user from server\n" +
            "/ban [userID]       - Ban user permanently\n" +
            "/tempban [id] [min] - Temporarily ban user\n" +
            "/unban [userID]     - Unban user\n" +
            "/mute [room] [id]   - Mute user in room\n" +
            "/unmute [room] [id] - Unmute user in room\n" +
            "/appeals            - View pending ban appeals\n\n" +
            "* TIPS:*\n" +
            "*******************************\n" +
            "* Use buttons on the left for quick access\n" +
            "* Your messages are saved across sessions\n" +
            "* Press Enter to send messages quickly\n" +
            "* Change your status in the left panel\n"
        );
        
        JScrollPane scrollPane = new JScrollPane(helpText);
        scrollPane.setBorder(null);
        
        JButton closeButton = createStyledButton("CLOSE", accentColor);
        closeButton.setPreferredSize(new Dimension(150, 50));
        closeButton.addActionListener(e -> helpDialog.dispose());
        
        JPanel bottomPanel = new JPanel();
        bottomPanel.setBackground(primaryColor);
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        bottomPanel.add(closeButton);
        
        helpDialog.add(headerPanel, BorderLayout.NORTH);
        helpDialog.add(scrollPane, BorderLayout.CENTER);
        helpDialog.add(bottomPanel, BorderLayout.SOUTH);
        
        helpDialog.setVisible(true);
    }

    private void showLoginOrSignupDialog() {
        JDialog authDialog = new JDialog(this, "Login or Sign Up", true);
        authDialog.setSize(450, 300);
        authDialog.setLocationRelativeTo(this);
        authDialog.setLayout(new BorderLayout(10, 10));
        authDialog.getContentPane().setBackground(primaryColor);
        authDialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        
        JPanel headerPanel = new JPanel();
        headerPanel.setBackground(secondaryColor);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JLabel titleLabel = new JLabel("Welcome to Advanced Chat");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 24));
        titleLabel.setForeground(textColor);
        headerPanel.add(titleLabel);
        
        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new BoxLayout(buttonPanel, BoxLayout.Y_AXIS));
        buttonPanel.setBackground(primaryColor);
        buttonPanel.setBorder(BorderFactory.createEmptyBorder(30, 50, 30, 50));
        
        JButton loginButton = createStyledButton("LOGIN", accentColor);
        loginButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        loginButton.setMaximumSize(new Dimension(300, 60));
        loginButton.addActionListener(e -> {
            authDialog.dispose();
            showLoginDialog();
        });
        
        JButton signupButton = createStyledButton("SIGN UP*", successColor);
        signupButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        signupButton.setMaximumSize(new Dimension(300, 60));
        signupButton.addActionListener(e -> {
            authDialog.dispose();
            showSignupDialog();
        });
        
        buttonPanel.add(loginButton);
        buttonPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        buttonPanel.add(signupButton);
        
        authDialog.add(headerPanel, BorderLayout.NORTH);
        authDialog.add(buttonPanel, BorderLayout.CENTER);
        
        authDialog.setVisible(true);
    }

    private void showLoginDialog() {
        JDialog loginDialog = new JDialog(this, "*Login*", true);
        loginDialog.setSize(450, 350);
        loginDialog.setLocationRelativeTo(this);
        loginDialog.setLayout(new BorderLayout(10, 10));
        loginDialog.getContentPane().setBackground(primaryColor);
        
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(primaryColor);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        
        JLabel titleLabel = new JLabel("*Login to Your Account*");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        titleLabel.setForeground(textColor);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JLabel idLabel = new JLabel("*User ID:*");
        idLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        idLabel.setForeground(textColor);
        
        JTextField idField = new JTextField();
        idField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        idField.setMaximumSize(new Dimension(380, 40));
        idField.setBackground(secondaryColor);
        idField.setForeground(textColor);
        idField.setCaretColor(textColor);
        
        JLabel passwordLabel = new JLabel("*Password:*");
        passwordLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        passwordLabel.setForeground(textColor);
        
        JPasswordField passwordField = new JPasswordField();
        passwordField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        passwordField.setMaximumSize(new Dimension(380, 40));
        passwordField.setBackground(secondaryColor);
        passwordField.setForeground(textColor);
        passwordField.setCaretColor(textColor);
        
        JButton loginButton = createStyledButton("*LOGIN*", accentColor);
        loginButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        loginButton.setMaximumSize(new Dimension(200, 50));
        loginButton.addActionListener(e -> {
            String id = idField.getText().trim();
            String password = new String(passwordField.getPassword());
            
            if (!id.isEmpty() && !password.isEmpty()) {
                userId = id;
                storedPassword = password;
                loginDialog.dispose();
                
                if (connectToServerForLogin(password, false)) {
                    userNameLabel.setText("*" + userName + "*");
                    userIdLabel.setText("ID: " + userId);
                    statusLabel.setText("*Connected*");
                    statusLabel.setForeground(successColor);
                    logoutButton.setEnabled(true);
                    isConnected = true;
                    appendToChat(">> *Successfully logged in as " + userName + "!*\n", successColor);
                }
            } else {
                JOptionPane.showMessageDialog(loginDialog,
                    "*Please fill in all fields!*",
                    "*Error*",
                    JOptionPane.ERROR_MESSAGE);
            }
        });
        
        JButton backButton = createStyledButton("*BACK*", dangerColor);
        backButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        backButton.setMaximumSize(new Dimension(200, 50));
        backButton.addActionListener(e -> {
            loginDialog.dispose();
            showLoginOrSignupDialog();
        });
        
        contentPanel.add(titleLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 25)));
        contentPanel.add(idLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(idField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        contentPanel.add(passwordLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(passwordField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 25)));
        contentPanel.add(loginButton);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        contentPanel.add(backButton);
        
        loginDialog.add(contentPanel, BorderLayout.CENTER);
        loginDialog.setVisible(true);
    }

    private void showSignupDialog() {
        JDialog signupDialog = new JDialog(this, "*Sign Up*", true);
        signupDialog.setSize(450, 450);
        signupDialog.setLocationRelativeTo(this);
        signupDialog.setLayout(new BorderLayout(10, 10));
        signupDialog.getContentPane().setBackground(primaryColor);
        
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(primaryColor);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        
        JLabel titleLabel = new JLabel("*Create New Account*");
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        titleLabel.setForeground(textColor);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        JLabel nameLabel = new JLabel("*Display Name:*");
        nameLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        nameLabel.setForeground(textColor);
        
        JTextField nameField = new JTextField();
        nameField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        nameField.setMaximumSize(new Dimension(380, 40));
        nameField.setBackground(secondaryColor);
        nameField.setForeground(textColor);
        nameField.setCaretColor(textColor);
        
        JLabel idLabel = new JLabel("*User ID (unique):*");
        idLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        idLabel.setForeground(textColor);
        
        JTextField idField = new JTextField();
        idField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        idField.setMaximumSize(new Dimension(380, 40));
        idField.setBackground(secondaryColor);
        idField.setForeground(textColor);
        idField.setCaretColor(textColor);
        
        JLabel passwordLabel = new JLabel("*Password:*");
        passwordLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));
        passwordLabel.setForeground(textColor);
        
        JPasswordField passwordField = new JPasswordField();
        passwordField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        passwordField.setMaximumSize(new Dimension(380, 40));
        passwordField.setBackground(secondaryColor);
        passwordField.setForeground(textColor);
        passwordField.setCaretColor(textColor);
        
        JButton signupButton = createStyledButton("*SIGN UP*", successColor);
        signupButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        signupButton.setMaximumSize(new Dimension(200, 50));
        signupButton.addActionListener(e -> {
            String name = nameField.getText().trim();
            String id = idField.getText().trim();
            String password = new String(passwordField.getPassword());
            
            if (!name.isEmpty() && !id.isEmpty() && !password.isEmpty()) {
                signupDialog.dispose();
                
                if (connectToServerForSignup(name, id, password)) {
                    JOptionPane.showMessageDialog(this,
                        "*Account created successfully!*\n*You can now login with your credentials.*",
                        "*Success*",
                        JOptionPane.INFORMATION_MESSAGE);
                    showLoginOrSignupDialog();
                }
            } else {
                JOptionPane.showMessageDialog(signupDialog,
                    "*Please fill in all fields!*",
                    "*Error*",
                    JOptionPane.ERROR_MESSAGE);
            }
        });
        
        JButton backButton = createStyledButton("*BACK*", dangerColor);
        backButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        backButton.setMaximumSize(new Dimension(200, 50));
        backButton.addActionListener(e -> {
            signupDialog.dispose();
            showLoginOrSignupDialog();
        });
        
        contentPanel.add(titleLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        contentPanel.add(nameLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(nameField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        contentPanel.add(idLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(idField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        contentPanel.add(passwordLabel);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        contentPanel.add(passwordField);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 25)));
        contentPanel.add(signupButton);
        contentPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        contentPanel.add(backButton);
        
        signupDialog.add(contentPanel, BorderLayout.CENTER);
        signupDialog.setVisible(true);
    }

    private boolean connectToServerForSignup(String name, String id, String password) {
        try {
            socket = new Socket(HOST, PORT);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            
            String line;
            while ((line = in.readLine()) != null) {
                if (line.equals("SUBMIT_AUTH_TYPE")) {
                    out.println("SIGNUP");
                } else if (line.equals("SUBMIT_NAME")) {
                    out.println(name);
                } else if (line.equals("SUBMIT_ID")) {
                    out.println(id);
                } else if (line.equals("SUBMIT_PASSWORD")) {
                    out.println(password);
                } else if (line.startsWith("SIGNUP_SUCCESS")) {
                    return true;
                } else if (line.startsWith("SIGNUP_FAILED") || line.startsWith("ERROR")) {
                    final String errorMsg = line;
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(ChatClient_v002.this,
                            errorMsg,
                            "*Signup Error*",
                            JOptionPane.ERROR_MESSAGE);
                    });
                    return false;
                }
            }
        } catch (IOException e) {
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(ChatClient_v002.this,
                    "*Cannot connect to server. Make sure server is running on " + HOST + ":" + PORT + "*",
                    "*Connection Error*",
                    JOptionPane.ERROR_MESSAGE);
            });
        }
        return false;
    }

    private void showSplashScreen() {
        JWindow splash = new JWindow();
        splash.setSize(600, 400);
        splash.setLocationRelativeTo(null);
        
        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(primaryColor);
        content.setBorder(BorderFactory.createLineBorder(accentColor, 3));
        
        JLabel titleLabel = new JLabel("*ADVANCED CHAT SYSTEM*", JLabel.CENTER);
        titleLabel.setFont(new Font("Monospaced", Font.BOLD, 36));
        titleLabel.setForeground(accentColor);
        
        JLabel versionLabel = new JLabel("*Version 2.0*", JLabel.CENTER);
        versionLabel.setFont(new Font("Monospaced", Font.PLAIN, 18));
        versionLabel.setForeground(textColor);
        
        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setBackground(secondaryColor);
        progressBar.setForeground(accentColor);
        
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setBackground(primaryColor);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(50, 50, 50, 50));
        
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        versionLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        progressBar.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        centerPanel.add(titleLabel);
        centerPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        centerPanel.add(versionLabel);
        centerPanel.add(Box.createRigidArea(new Dimension(0, 50)));
        centerPanel.add(progressBar);
        
        content.add(centerPanel, BorderLayout.CENTER);
        splash.setContentPane(content);
        splash.setVisible(true);
        
        // Show splash for 3 seconds
        new Thread(() -> {
            try {
                Thread.sleep(3000);
                SwingUtilities.invokeLater(() -> {
                    splash.dispose();
                    setVisible(true);
                    showLoginOrSignupDialog();
                });
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }).start();
    }
    
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        SwingUtilities.invokeLater(() -> {
            ChatClient_v002 gui = new ChatClient_v002();
            gui.showSplashScreen();
        });
    }
}