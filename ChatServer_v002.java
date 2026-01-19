package chatserver_v002;

import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public class ChatServer_v002 {
   
    private static final int PORT = 5000;
    private static final String LOG_FILE = "chat_logs.txt";
    private static final String USERS_FILE = "users_data.txt";
    private static final int MESSAGE_RATE_LIMIT = 5; // messages per 10 seconds
    
    // DATA STORES                                                                         
                                                                                           
    private static final Map<String, ClientHandler> activeUsers = new ConcurrentHashMap<>();
    private static final Set<String> bannedUsers = ConcurrentHashMap.newKeySet();
    private static final Set<String> bannedIPs = ConcurrentHashMap.newKeySet();
    private static final Map<String, UserAccount> userAccounts = new ConcurrentHashMap<>();
    private static final Map<String, AppealInfo> appealRequests = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> appealDecisions = new ConcurrentHashMap<>();
    private static final Map<String, ChatRoom> chatRooms = new ConcurrentHashMap<>();
    private static final Map<String, List<String>> messageHistory = new ConcurrentHashMap<>();
    private static final Map<String, Set<String>> mutedUsers = new ConcurrentHashMap<>();
    private static final Map<String, TemporaryBan> tempBans = new ConcurrentHashMap<>();
    private static final Map<String, Integer> userWarnings = new ConcurrentHashMap<>();
    private static final Map<String, UserStatistics> userStats = new ConcurrentHashMap<>();
    private static final Map<String, List<String>> userChatHistory = new ConcurrentHashMap<>(); 
    private static final ExecutorService pool = Executors.newCachedThreadPool();
    
    private static long serverStartTime = System.currentTimeMillis();

    public static void main(String[] args) {
        // Display welcome banner
        printWelcomeBanner();
        
        loadUserData();
        loadChatHistory();
        initializeDefaultRooms();
        
        System.out.println("\n*" + repeatChar('=', 44) + "*");
        System.out.println("*   ADVANCED CHAT SERVER STARTED on " + PORT + "     *");
        System.out.println("*" + repeatChar('=', 44) + "*");
        System.out.println("\n>> USER COMMANDS: kick, ban, tempban, unban, mute, unmute, warn");
        System.out.println(">> MANAGEMENT: promote, demote, list, online, stats [id]");
        System.out.println(">> APPEALS: appeals, accept [id], decline [id], clearappeal [id]");
        System.out.println(">> ROOMS: rooms, createroom [name], deleteroom [name]");
        System.out.println(">> SYSTEM: broadcast [msg], save, shutdown");

        // Auto-save thread
        new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(300000); // Save every 5 minutes
                    saveUserData();
                    saveChatHistory();
                } catch (InterruptedException e) {}
            }
        }).start();

        // Temp ban checker thread
        new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(60000); // Check every minute
                    checkExpiredBans();
                } catch (InterruptedException e) {}
            }
        }).start();

        // Server command handler
        new Thread(() -> {
            Scanner serverScanner = new Scanner(System.in);
            while (serverScanner.hasNextLine()) {
                handleServerCommand(serverScanner.nextLine());
            }
        }).start();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                pool.execute(new ClientHandler(clientSocket));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    private static String repeatChar(char c, int count) {
        return new String(new char[count]).replace('\0', c);
    }

    private static void initializeDefaultRooms() {
        if (!chatRooms.containsKey("general")) chatRooms.put("general", new ChatRoom("general", "Main chat room", false, ""));
        if (!chatRooms.containsKey("gaming")) chatRooms.put("gaming", new ChatRoom("gaming", "Gaming discussions", false, ""));
        if (!chatRooms.containsKey("support")) chatRooms.put("support", new ChatRoom("support", "Help and support", false, ""));
        
        messageHistory.putIfAbsent("general", new ArrayList<>());
        messageHistory.putIfAbsent("gaming", new ArrayList<>());
        messageHistory.putIfAbsent("support", new ArrayList<>());
    }

    private static void checkExpiredBans() {
        long currentTime = System.currentTimeMillis();
        List<String> toRemove = new ArrayList<>();
        
        for (Map.Entry<String, TemporaryBan> entry : tempBans.entrySet()) {
            if (currentTime >= entry.getValue().expiryTime) {
                toRemove.add(entry.getKey());
                bannedUsers.remove(entry.getKey());
                System.out.println(">> *AUTO-UNBAN* ID " + entry.getKey() + " (temp ban expired)");
                logAction("Auto-unbanned ID: " + entry.getKey() + " (temp ban expired)");
            }
        }
        
        toRemove.forEach(tempBans::remove);
        if (!toRemove.isEmpty()) saveUserData();
    }

    private static void handleServerCommand(String command) {
        String[] parts = command.trim().split(" ", 2);
        String action = parts[0].toLowerCase();
        String param = parts.length > 1 ? parts[1].trim() : "";

        switch (action) {
            case "kick":
                ClientHandler targetKick = activeUsers.get(param);
                if (targetKick != null) {
                    targetKick.sendMessage("KICKED_BY_ADMIN");
                    targetKick.disconnect();
                    logAction("SERVER kicked ID: " + param);
                } else System.out.println(">> ID not found.");
                break;

            case "ban":
                ClientHandler targetBan = activeUsers.get(param);
                bannedUsers.add(param);
                if (targetBan != null) {
                    bannedIPs.add(targetBan.getIP());
                    targetBan.sendMessage("BANNED_BY_ADMIN");
                    targetBan.disconnect();
                }
                logAction("SERVER banned ID: " + param);
                System.out.println(">> ID " + param + " *BANNED* permanently.");
                saveUserData();
                break;

            case "tempban":
                String[] tempBanParts = param.split(" ", 2);
                if (tempBanParts.length == 2) {
                    String id = tempBanParts[0];
                    int minutes = Integer.parseInt(tempBanParts[1]);
                    ClientHandler targetTemp = activeUsers.get(id);
                    
                    long expiryTime = System.currentTimeMillis() + (minutes * 60000L);
                    tempBans.put(id, new TemporaryBan(expiryTime));
                    bannedUsers.add(id);
                    
                    if (targetTemp != null) {
                        targetTemp.sendMessage("TEMP_BANNED " + minutes);
                        targetTemp.disconnect();
                    }
                    System.out.println(">> ID " + id + " *TEMP-BANNED* for " + minutes + " minutes.");
                    logAction("SERVER temp-banned ID " + id + " for " + minutes + " minutes");
                    saveUserData();
                } else {
                    System.out.println(">> Usage: tempban [id] [minutes]");
                }
                break;

            case "unban":
                if (bannedUsers.contains(param) || tempBans.containsKey(param) || appealRequests.containsKey(param) || appealDecisions.containsKey(param)) {
                    // Remove from all ban related structures
                    bannedUsers.remove(param);
                    tempBans.remove(param);
                    appealRequests.remove(param);
                    appealDecisions.remove(param);
                    userWarnings.remove(param); // Also clear warnings
                    
                    // Clear IP ban for this user if they are re online or in user accounts
                    UserAccount account = userAccounts.get(param);
                    if (account != null) {
                        // Try to find and remove their IP from banned IPs
                        // Note: We can't reliably remove IP unless user is currently connected
                        // So we'll just note it here 
                    }
                    
                    // If user is currently connected (somehow), clear their IP
                    for (ClientHandler client : activeUsers.values()) {
                        if (client.id != null && client.id.equals(param)) {
                            bannedIPs.remove(client.ip);
                            break;
                        }
                    }
                    
                    System.out.println(">> ID " + param + " *UNBANNED* completely (cleared from all ban lists).");
                    logAction("SERVER unbanned ID: " + param);
                    saveUserData(); // Save immediately after unban
                } else {
                    System.out.println(">> ID " + param + " is not banned or has no pending appeals.");
                }
                break;

            case "mute":
                String[] muteParts = param.split(" ", 2);
                if (muteParts.length == 2) {
                    String roomName = muteParts[0];
                    String targetId = muteParts[1];
                    mutedUsers.computeIfAbsent(roomName, k -> ConcurrentHashMap.newKeySet()).add(targetId);
                    System.out.println(">> ID " + targetId + " *MUTED* in room: " + roomName);
                    ClientHandler user = activeUsers.get(targetId);
                    if (user != null) {
                        user.sendMessage(">> SYSTEM: You have been *MUTED* in room: " + roomName);
                    }
                } else System.out.println(">> Usage: mute [room] [id]");
                break;

            case "unmute":
                String[] unmuteParts = param.split(" ", 2);
                if (unmuteParts.length == 2) {
                    String roomName = unmuteParts[0];
                    String targetId = unmuteParts[1];
                    Set<String> muted = mutedUsers.get(roomName);
                    if (muted != null && muted.remove(targetId)) {
                        System.out.println(">> ID " + targetId + " *UNMUTED* in room: " + roomName);
                        ClientHandler user = activeUsers.get(targetId);
                        if (user != null) {
                            user.sendMessage(">> SYSTEM: You have been *UNMUTED* in room: " + roomName);
                        }
                    }
                } else System.out.println(">> Usage: unmute [room] [id]");
                break;

            case "warn":
                ClientHandler warnUser = activeUsers.get(param);
                if (warnUser != null) {
                    int warnings = userWarnings.getOrDefault(param, 0) + 1;
                    userWarnings.put(param, warnings);
                    warnUser.sendMessage(">> *WARNING*! You have " + warnings + "/3 warnings. (3 = Auto-Ban)");
                    System.out.println(">> ID " + param + " warned (" + warnings + "/3)");
                    
                    if (warnings >= 3) {
                        bannedUsers.add(param);
                        warnUser.sendMessage("BANNED_BY_ADMIN");
                        warnUser.disconnect();
                        System.out.println(">> ID " + param + " *AUTO-BANNED* (3 warnings)");
                        logAction("ID " + param + " auto-banned after 3 warnings");
                        saveUserData();
                    }
                } else System.out.println(">> ID not found.");
                break;

            case "promote":
                ClientHandler userPromote = activeUsers.get(param);
                if (userPromote != null) {
                    userPromote.setRole("ADMIN");
                    System.out.println(">> ID " + param + " promoted to *ADMIN*.");
                } else System.out.println(">> ID not found.");
                break;

            case "demote":
                ClientHandler userDemote = activeUsers.get(param);
                if (userDemote != null) {
                    userDemote.setRole("USER");
                    System.out.println(">> ID " + param + " demoted to *USER*.");
                } else System.out.println(">> ID not found.");
                break;

            case "list":
                System.out.println(">> Active Users: " + activeUsers.keySet());
                System.out.println(">> Banned IDs: " + bannedUsers);
                System.out.println(">> Temp Bans: " + tempBans.keySet());
                System.out.println(">> Pending Appeals: " + appealRequests.keySet());
                System.out.println(">> Registered Accounts: " + userAccounts.size());
                break;

            case "online":
                System.out.println("\n*" + repeatChar('=', 45) + "*");
                System.out.println("*" + centerText("ONLINE USERS", 45) + "*");
                System.out.println("*" + repeatChar('=', 45) + "*");
                for (ClientHandler client : activeUsers.values()) {
                    System.out.println("* " + client.getDisplayInfo());
                }
                System.out.println("*" + repeatChar('=', 45) + "*\n");
                break;

            case "stats":
                UserStatistics stats = userStats.get(param);
                if (stats != null) {
                    System.out.println("\n*" + repeatChar('=', 45) + "*");
                    System.out.println("*" + centerText("STATISTICS FOR " + param, 45) + "*");
                    System.out.println("*" + repeatChar('=', 45) + "*");
                    System.out.println("* Messages Sent: " + stats.messagesSent);
                    System.out.println("* Commands Used: " + stats.commandsUsed);
                    System.out.println("* Warnings: " + userWarnings.getOrDefault(param, 0));
                    System.out.println("* Last Seen: " + stats.getLastSeenFormatted());
                    System.out.println("*" + repeatChar('=', 45) + "*\n");
                } else System.out.println(">> No stats found for ID: " + param);
                break;

            case "appeals":
                if (appealRequests.isEmpty()) {
                    System.out.println(">> No pending appeals.");
                } else {
                    System.out.println("\n*" + repeatChar('=', 45) + "*");
                    System.out.println("*" + centerText("PENDING APPEALS", 45) + "*");
                    System.out.println("*" + repeatChar('=', 45) + "*");
                    for (Map.Entry<String, AppealInfo> entry : appealRequests.entrySet()) {
                        System.out.println("* ID: " + entry.getKey());
                        System.out.println("* Name: " + entry.getValue().name);
                        System.out.println("* Reason: " + entry.getValue().reason);
                        System.out.println("* " + repeatChar('-', 43));
                    }
                    System.out.println("*" + repeatChar('=', 45) + "*\n");
                }
                break;

            case "accept":
                if (appealRequests.containsKey(param)) {
                    String appealName = appealRequests.get(param).name;
                    appealRequests.remove(param);
                    appealDecisions.put(param, true);
                    bannedUsers.remove(param);
                    tempBans.remove(param);
                    userWarnings.remove(param);
                    
                    // Clear IP ban for this user
                    String userIp = null;
                    for (ClientHandler client : activeUsers.values()) {
                        if (client.id != null && client.id.equals(param)) {
                            userIp = client.ip;
                            break;
                        }
                    }
                    if (userIp != null) {
                        bannedIPs.remove(userIp);
                    }
                    
                    System.out.println(">> Appeal *APPROVED* for ID " + param + " (" + appealName + "). They can login now.");
                    logAction("Appeal accepted for ID: " + param);
                    saveUserData();
                } else System.out.println(">> No appeal for ID: " + param);
                break;

            case "decline":
                if (appealRequests.containsKey(param)) {
                    String appealName = appealRequests.get(param).name;
                    appealRequests.remove(param);
                    appealDecisions.put(param, false);
                    System.out.println(">> Appeal *DECLINED* for ID " + param + " (" + appealName + ").");
                    logAction("Appeal declined for ID: " + param);
                    saveUserData();
                } else System.out.println(">> No appeal for ID: " + param);
                break;
                
            case "clearappeal":
                appealRequests.remove(param);
                appealDecisions.remove(param);
                System.out.println(">> Appeal data cleared for ID: " + param);
                logAction("Appeal data cleared for ID: " + param);
                saveUserData();
                break;

            case "rooms":
                System.out.println("\n*" + repeatChar('=', 45) + "*");
                System.out.println("*" + centerText("CHAT ROOMS", 45) + "*");
                System.out.println("*" + repeatChar('=', 45) + "*");
                for (Map.Entry<String, ChatRoom> entry : chatRooms.entrySet()) {
                    ChatRoom room = entry.getValue();
                    String lock = room.isPrivate ? "*LOCKED*" : "*OPEN*";
                    System.out.println("* " + lock + " " + entry.getKey() + " - " + room.description);
                }
                System.out.println("*" + repeatChar('=', 45) + "*\n");
                break;

            case "createroom":
                String[] roomParts = param.split(" ", 3);
                if (roomParts.length >= 1) {
                    String roomName = roomParts[0].toLowerCase();
                    String desc = roomParts.length > 1 ? roomParts[1] : "Custom room";
                    boolean isPrivate = roomParts.length > 2;
                    String password = isPrivate ? roomParts[2] : "";
                    
                    if (!chatRooms.containsKey(roomName)) {
                        chatRooms.put(roomName, new ChatRoom(roomName, desc, isPrivate, password));
                        messageHistory.put(roomName, new ArrayList<>());
                        System.out.println(">> Room '" + roomName + "' *CREATED*!");
                        broadcastToAll(">> *NEW ROOM* Created: " + roomName + " - " + desc);
                    } else System.out.println(">> Room already exists.");
                } else System.out.println(">> Usage: createroom [name] [description] [password (optional)]");
                break;

            case "deleteroom":
                if (chatRooms.containsKey(param) && !param.equals("general")) {
                    chatRooms.remove(param);
                    messageHistory.remove(param);
                    System.out.println(">> Room '" + param + "' *DELETED*.");
                } else System.out.println(">> Cannot delete default room or room not found.");
                break;

            case "broadcast":
                if (!param.isEmpty()) {
                    broadcastToAll(">> *SERVER ANNOUNCEMENT*: " + param);
                    System.out.println(">> Broadcast sent!");
                }
                break;

            case "save":
                saveUserData();
                saveChatHistory();
                System.out.println(">> All data *SAVED*!");
                break;

            case "shutdown":
                System.out.println(">> Shutting down server...");
                saveUserData();
                saveChatHistory();
                broadcastToAll(">> *SERVER SHUTTING DOWN*");
                System.exit(0);
                break;

            default:
                System.out.println(">> Unknown command: " + action);
        }
    }
    
    private static String centerText(String text, int width) {
        int padding = (width - text.length()) / 2;
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < padding; i++) result.append(" ");
        result.append(text);
        while (result.length() < width) result.append(" ");
        return result.toString();
    }

    public static void broadcast(String message, String room, ClientHandler excludeSender) {
        for (ClientHandler client : activeUsers.values()) {
            if (client != excludeSender && client.getCurrentRoom().equals(room)) {
                client.sendMessage(message);
            }
        }
        
        // Save to history
        List<String> history = messageHistory.get(room);
        if (history != null) {
            history.add(getTimestamp() + " " + message);
            if (history.size() > 100) history.remove(0); // Keep last 100 messages
        }
    }

    public static void broadcastToAll(String message) {
        for (ClientHandler client : activeUsers.values()) {
            client.sendMessage(message);
        }
    }

    public static boolean submitAppeal(String id, String name, String reason) {
        if (!bannedUsers.contains(id)) return false;
        if (appealRequests.containsKey(id)) return false;
        
        appealRequests.put(id, new AppealInfo(name, reason));
        System.out.println("\n>> *NEW APPEAL* from ID: " + id + " (Name: " + name + ")");
        System.out.println(">> Reason: " + reason);
        System.out.println(">> Type 'accept " + id + "' or 'decline " + id + "'\n");
        
        // Notify online admins
        for (ClientHandler admin : activeUsers.values()) {
            if (admin.role.equals("ADMIN") || admin.role.equals("MODERATOR")) {
                admin.sendMessage(">> *NEW APPEAL* from " + name + " (#" + id + ")");
                admin.sendMessage(">> Reason: " + reason);
                admin.sendMessage(">> Type '/accept " + id + "' or '/decline " + id + "'");
            }
        }
        
        return true;
    }

    public static Boolean checkAppealDecision(String id) {
        return appealDecisions.get(id);
    }

    public static void clearAppealDecision(String id) {
        appealDecisions.remove(id);
    }

    public static boolean isIPBanned(String ip) {
        return bannedIPs.contains(ip);
    }

    public static boolean isMuted(String room, String id) {
        Set<String> muted = mutedUsers.get(room);
        return muted != null && muted.contains(id);
    }

    public static ChatRoom getRoom(String roomName) {
        return chatRooms.get(roomName);
    }

    public static List<String> getRoomHistory(String room) {
        return messageHistory.getOrDefault(room, new ArrayList<>());
    }
    
    private static void saveToPersonalHistory(String userId, String message) {
        List<String> history = userChatHistory.computeIfAbsent(userId, k -> new ArrayList<>());
        history.add(message);
        
        // Keep last 50 messages per user
        if (history.size() > 50) {
            history.remove(0);
        }
    }

    public static void updateUserStats(String id, boolean isMessage) {
        UserStatistics stats = userStats.computeIfAbsent(id, k -> new UserStatistics());
        if (isMessage) stats.messagesSent++;
        else stats.commandsUsed++;
        stats.lastSeen = System.currentTimeMillis();
    }

    private static void logAction(String action) {
        try (FileWriter fw = new FileWriter(LOG_FILE, true)) {
            fw.write(getTimestamp() + " " + action + "\n");
        } catch (IOException e) {}
    }

    private static String getTimestamp() {
        return new SimpleDateFormat("[HH:mm:ss]").format(new Date());
    }
    
    private static void printWelcomeBanner() {
        System.out.println("*******************************************************************");
        System.out.println("*                                                                 *");
        System.out.println("*        ****     *  *   ***   *****                              *");
        System.out.println("*       *        *    * *   *    *                                *");
        System.out.println("*       *        ****** *****    *                                *");
        System.out.println("*       *        *    * *   *    *                                *");
        System.out.println("*        ****    *    * *   *    *                                *");
        System.out.println("*                                                                 *");
        System.out.println("*            Advanced Multi-Room Chat System                      *");
        System.out.println("*                    Version 2.0                                  *");
        System.out.println("*                                                                 *");
        System.out.println("*******************************************************************");
        // Pause for effects
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {}
        
        // Clear screen effect (add some newlines)
        for (int i = 0; i < 2; i++) {
            System.out.println();
        }
    }

    private static void saveUserData() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(USERS_FILE))) {
            // Save all data structures
            oos.writeObject(new HashMap<>(userAccounts));
            oos.writeObject(new HashSet<>(bannedUsers));
            oos.writeObject(new HashMap<>(tempBans));
            oos.writeObject(new HashMap<>(appealRequests));
            oos.writeObject(new HashMap<>(appealDecisions));
            oos.writeObject(new HashMap<>(userStats));
            oos.writeObject(new HashMap<>(userWarnings));
            oos.writeObject(new HashMap<>(userChatHistory));
        } catch (IOException e) {
            System.out.println(">> Error saving user data: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static void loadUserData() {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(USERS_FILE))) {
            // LOAD ORDER MUST MATCH SAVE ORDER
            userAccounts.putAll((Map<String, UserAccount>) ois.readObject());
            bannedUsers.addAll((Set<String>) ois.readObject());
            tempBans.putAll((Map<String, TemporaryBan>) ois.readObject());
            appealRequests.putAll((Map<String, AppealInfo>) ois.readObject());
            appealDecisions.putAll((Map<String, Boolean>) ois.readObject());
            userStats.putAll((Map<String, UserStatistics>) ois.readObject());
            userWarnings.putAll((Map<String, Integer>) ois.readObject());
            userChatHistory.putAll((Map<String, List<String>>) ois.readObject());
            System.out.println(">> User data loaded successfully. Registered accounts: " + userAccounts.size());
        } catch (FileNotFoundException e) {
            System.out.println(">> No previous user data found. Starting fresh.");
        } catch (Exception e) {
            // CATCHES CLASSCASTEXCEPTION OR CORRUPTION
            System.out.println(">> [WARNING] User data corrupted or version mismatch. Resetting data to default.");
            userAccounts.clear();
            bannedUsers.clear();
            tempBans.clear();
            appealRequests.clear();
            appealDecisions.clear();
            userStats.clear();
            userWarnings.clear();
            userChatHistory.clear();
        }
    }

    private static void saveChatHistory() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream("chat_history.dat"))) {
            oos.writeObject(new HashMap<>(messageHistory));
        } catch (IOException e) {}
    }

    @SuppressWarnings("unchecked")
    private static void loadChatHistory() {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream("chat_history.dat"))) {
            messageHistory.putAll((Map<String, List<String>>) ois.readObject());
        } catch (IOException | ClassNotFoundException e) {}
    }

    // Inner Classes
    static class AppealInfo implements Serializable {
        String name, reason;
        long timestamp;
        
        AppealInfo(String name, String reason) {
            this.name = name;
            this.reason = reason;
            this.timestamp = System.currentTimeMillis();
        }
    }

    static class TemporaryBan implements Serializable {
        long expiryTime;
        
        TemporaryBan(long expiryTime) {
            this.expiryTime = expiryTime;
        }
    }

    static class ChatRoom implements Serializable {
        String name, description, password;
        boolean isPrivate;
        
        ChatRoom(String name, String description, boolean isPrivate, String password) {
            this.name = name;
            this.description = description;
            this.isPrivate = isPrivate;
            this.password = password;
        }
    }

    static class UserAccount implements Serializable {
        String id, name, password, bio;
        String role = "USER"; // USER, MODERATOR, ADMIN
        Set<String> friends = new HashSet<>();
        
        UserAccount(String id, String name, String password) {
            this.id = id;
            this.name = name;
            this.password = password;
            this.bio = "No bio yet";
        }
    }

    static class UserStatistics implements Serializable {
        int messagesSent = 0;
        int commandsUsed = 0;
        long lastSeen = System.currentTimeMillis();
        
        String getLastSeenFormatted() {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(lastSeen));
        }
    }

    // Client Handler
    private static class ClientHandler implements Runnable {
        private Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private String name, id, ip, role = "USER", currentRoom = "general";
        private long lastMessageTime = 0;
        private int messageCount = 0;

        public ClientHandler(Socket socket) {
            this.socket = socket;
            this.ip = socket.getInetAddress().getHostAddress();
        }

        public void setRole(String role) {
            this.role = role;
            sendMessage(">> SYSTEM: Your role is now: *" + role + "*");
        }

        public String getCurrentRoom() { return currentRoom; }
        public String getIP() { return ip; }
        
        public String getDisplayInfo() {
            String roleTag = role.equals("ADMIN") ? "[*ADMIN*]" : role.equals("MODERATOR") ? "[*MOD*]" : "";
            return String.format("%-15s %-10s %-10s %s", name, "#" + id, currentRoom, roleTag);
        }

        public void disconnect() {
            try { socket.close(); } catch (IOException e) {}
        }

        public void sendMessage(String msg) {
            if (out != null) {
                out.println(msg);
            }
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                // Check IP ban
                if (isIPBanned(ip)) {
                    out.println("ERROR_IP_BANNED");
                    return;
                }

                // Auth type selection
                out.println("SUBMIT_AUTH_TYPE");
                String authType = in.readLine();
                if (authType == null) return;
                authType = authType.trim().toUpperCase();

                if (authType.equals("SIGNUP")) {
                    // SIGNUP FLOW
                    out.println("SUBMIT_NAME");
                    String inputName = in.readLine();
                    if (inputName == null || inputName.trim().isEmpty()) {
                        out.println("ERROR: Name cannot be empty");
                        return;
                    }
                    inputName = inputName.trim();

                    out.println("SUBMIT_ID");
                    String inputId = in.readLine();
                    if (inputId == null || inputId.trim().isEmpty()) {
                        out.println("ERROR: ID cannot be empty");
                        return;
                    }
                    inputId = inputId.trim();

                    // Check if ID already exists
                    if (userAccounts.containsKey(inputId)) {
                        out.println("SIGNUP_FAILED: ID already exists. Please try logging in instead.");
                        System.out.println(">> SIGNUP FAILED: ID " + inputId + " already exists");
                        return;
                    }

                    out.println("SUBMIT_PASSWORD");
                    String inputPassword = in.readLine();
                    if (inputPassword == null || inputPassword.trim().isEmpty()) {
                        out.println("ERROR: Password cannot be empty");
                        return;
                    }
                    inputPassword = inputPassword.trim();

                    // Create account
                    UserAccount newAccount = new UserAccount(inputId, inputName, inputPassword);
                    userAccounts.put(inputId, newAccount);
                    
                    this.name = inputName;
                    this.id = inputId;
                    
                    out.println("SIGNUP_SUCCESS " + name);
                    System.out.println(">> *NEW ACCOUNT CREATED*: " + name + " (ID:" + id + ")");
                    logAction("Account created: " + name + " (ID:" + id + ")");
                    
                    // Save user data immediately after signup
                    saveUserData();
                    
                    // Close connection so user can login
                    return;

                } else if (authType.equals("LOGIN")) {
                    // LOGIN FLOW
                    out.println("SUBMIT_ID");
                    String inputId = in.readLine();
                    if (inputId == null || inputId.trim().isEmpty()) {
                        out.println("ERROR: ID cannot be empty");
                        return;
                    }
                    inputId = inputId.trim();

                    // Check if account exists
                    UserAccount account = userAccounts.get(inputId);
                    if (account == null) {
                        out.println("ACCOUNT_NOT_FOUND");
                        return;
                    }

                    // ===== FIXED BAN CHECK LOGIC =====
                    // IMPORTANT: Check if user is NOT banned first (they might have been unbanned)
                    if (!bannedUsers.contains(inputId) && !tempBans.containsKey(inputId)) {
                        // User is NOT banned   clear any old appeal data and continue to password check
                        appealRequests.remove(inputId);
                        appealDecisions.remove(inputId);
                        // Continue to password verification below
                    }
                    // User IS banned - handle ban logic
                    else if (bannedUsers.contains(inputId)) {
                        // 1. Check if Admin has already made a decision
                        if (appealDecisions.containsKey(inputId)) {
                            boolean accepted = appealDecisions.get(inputId);
                            if (accepted) {
                                // AUTO-UNBAN  Appeal was accepted
                                bannedUsers.remove(inputId);
                                appealDecisions.remove(inputId);
                                userWarnings.remove(inputId); // Clear warnings
                                out.println("APPEAL_ACCEPTED");
                                
                                // Clear any IP ban for this user
                                bannedIPs.remove(ip);
                                
                                // Continue to password check
                                // Do not return, let it flow to password verification
                            } else {
                                out.println("APPEAL_DECLINED");
                                appealDecisions.remove(inputId); // Clear decision after notifying
                                return;
                            }
                        }
                        // 2. Check if they have an active appeal waiting
                        else if (appealRequests.containsKey(inputId)) {
                            out.println("APPEAL_PENDING");
                            return;
                        }
                        // 3. Check if it is a temporary ban
                        else if (tempBans.containsKey(inputId)) {
                            TemporaryBan tempBan = tempBans.get(inputId);
                            if (tempBan != null) {
                                long remaining = (tempBan.expiryTime - System.currentTimeMillis()) / 60000;
                                if (remaining > 0) {
                                    out.println("ERROR_TEMP_BANNED " + remaining);
                                    return;
                                } else {
                                    // Temp ban expired, auto-unban
                                    bannedUsers.remove(inputId);
                                    tempBans.remove(inputId);
                                    System.out.println(">> *AUTO-UNBAN*: ID " + inputId + " (temp ban expired)");
                                    saveUserData();
                                    // Continue to password check
                                }
                            }
                        }
                        // 4. User is permanently banned and has not appealed yet
                        else {
                            out.println("ERROR_BANNED");
                            
                            // Handle the appeal submission
                            String response = in.readLine();
                            if (response != null && response.equals("SUBMIT_APPEAL")) {
                                String appealName = in.readLine();
                                String appealReason = in.readLine();
                                
                                if (appealName != null && appealReason != null && !appealReason.trim().isEmpty()) {
                                    if (submitAppeal(inputId, appealName, appealReason.trim())) {
                                        out.println("APPEAL_SUBMITTED");
                                        logAction("Appeal submitted by ID: " + inputId);
                                        saveUserData();
                                    } else {
                                        out.println("APPEAL_ALREADY_EXISTS");
                                    }
                                } else {
                                    out.println("APPEAL_INVALID");
                                }
                            } else {
                                out.println("APPEAL_CANCELLED");
                            }
                            return;
                        }
                    }

                    // Check if already logged in
                    if (activeUsers.containsKey(inputId)) {
                        out.println("ERROR: ID already logged in");
                        return;
                    }

                    out.println("SUBMIT_PASSWORD");
                    String inputPassword = in.readLine();
                    if (inputPassword == null || inputPassword.trim().isEmpty()) {
                        out.println("ERROR: Password cannot be empty");
                        return;
                    }
                    inputPassword = inputPassword.trim();

                    // Verify password
                    if (!account.password.equals(inputPassword)) {
                        out.println("LOGIN_FAILED: Invalid password");
                        return;
                    }

                    this.name = account.name;
                    this.id = inputId;
                    this.role = account.role;
                    activeUsers.put(id, this);
                    
                    out.println("LOGIN_SUCCESS " + name);

                } else {
                    out.println("ERROR: Invalid authentication type");
                    return;
                }

                // Send user's personal chat history (what they saw in previous session)
                List<String> personalHistory = userChatHistory.get(id);
                if (personalHistory != null && !personalHistory.isEmpty()) {
                    out.println("\n>> " + repeatChar('*', 40));
                    out.println(">> * Your Previous Chat History *");
                    out.println(">> " + repeatChar('*', 40));
                    for (String msg : personalHistory) {
                        out.println(msg);
                    }
                    out.println(">> " + repeatChar('*', 40) + "\n");
                }
                
                // Send recent room history
                List<String> history = getRoomHistory(currentRoom);
                if (!history.isEmpty()) {
                    out.println("\n>> " + repeatChar('*', 35));
                    out.println(">> * Recent Room Messages *");
                    out.println(">> " + repeatChar('*', 35));
                    int start = Math.max(0, history.size() - 10);
                    for (int i = start; i < history.size(); i++) {
                        out.println(history.get(i));
                    }
                    out.println(">> " + repeatChar('*', 35) + "\n");
                }

                System.out.println(">> " + name + " (ID:" + id + ") connected from " + ip);
                broadcast(">> *" + name + " (ID:" + id + ") joined the room.*", currentRoom, this);
                logAction(name + " (ID:" + id + ") connected");

                // Chat loop
                String message;
                while ((message = in.readLine()) != null) {
                    // Rate limiting
                    long currentTime = System.currentTimeMillis();
                    if (currentTime - lastMessageTime < 10000) {
                        messageCount++;
                        if (messageCount > MESSAGE_RATE_LIMIT) {
                            sendMessage(">> *RATE LIMIT*: Slow down! (Max " + MESSAGE_RATE_LIMIT + " messages per 10 seconds)");
                            continue;
                        }
                    } else {
                        messageCount = 0;
                        lastMessageTime = currentTime;
                    }

                    // Commands
                    if (message.startsWith("/")) {
                        handleCommand(message);
                        updateUserStats(id, false);
                    } else if (message.startsWith("@")) {
                        handlePrivateMessage(message);
                        updateUserStats(id, true);
                    } else {
                        // Check if muted
                        if (isMuted(currentRoom, id)) {
                            sendMessage(">> You are *MUTED* in this room.");
                            continue;
                        }

                        String rolePrefix = role.equals("ADMIN") ? "*[ADMIN]*" : role.equals("MODERATOR") ? "*[MOD]*" : "";
                        String formatted = getTimestamp() + " " + rolePrefix + "[" + name + " #" + id + "]: " + message;
                        broadcast(formatted, currentRoom, this);
                        
                        // Save to personal chat history
                        saveToPersonalHistory(id, formatted);
                        
                        updateUserStats(id, true);
                    }
                }
            } catch (IOException e) {
                // Connection closed
            } finally {
                if (id != null) {
                    activeUsers.remove(id);
                    broadcast(">> *" + name + " left the room.*", currentRoom, this);
                    updateUserStats(id, false);
                }
                disconnect();
            }
        }

        private void handleCommand(String message) {
            String[] parts = message.substring(1).split(" ", 2);
            String cmd = parts[0].toLowerCase();
            String param = parts.length > 1 ? parts[1] : "";

            switch (cmd) {
                case "kick":
                case "ban":
                    if (role.equals("ADMIN") || role.equals("MODERATOR")) {
                        handleServerCommand(cmd + " " + param);
                    } else sendMessage(">> Permission denied.");
                    break;

                case "quit":
                    disconnect();
                    break;

                case "rooms":
                    sendMessage("\n>> *Available Rooms:*");
                    for (String roomName : chatRooms.keySet()) {
                        ChatRoom room = chatRooms.get(roomName);
                        String lock = room.isPrivate ? "*[LOCKED]*" : "*[OPEN]*";
                        sendMessage(">>    " + lock + " " + roomName + " - " + room.description);
                    }
                    break;

                case "join":
                    ChatRoom targetRoom = getRoom(param);
                    if (targetRoom != null) {
                        if (targetRoom.isPrivate) {
                            sendMessage(">> Enter password:");
                            // Password check would go here
                        }
                        broadcast(">> " + name + " left the room.", currentRoom, this);
                        currentRoom = param;
                        broadcast(">> " + name + " joined the room.", currentRoom, this);
                        sendMessage(">> Switched to room: " + param);
                        
                        // Show recent messages
                        List<String> history = getRoomHistory(currentRoom);
                        if (!history.isEmpty()) {
                            int start = Math.max(0, history.size() - 5);
                            for (int i = start; i < history.size(); i++) {
                                sendMessage(history.get(i));
                            }
                        }
                    } else sendMessage(">> Room not found.");
                    break;

                case "invite":
                case "call":
                    String[] inviteParts = message.substring(cmd.length() + 2).split(" ", 2);
                    if (inviteParts.length >= 2) {
                        String targetUserId = inviteParts[0];
                        String roomToInvite = inviteParts[1];
                        
                        ClientHandler targetUser = activeUsers.get(targetUserId);
                        if (targetUser != null) {
                            targetUser.sendMessage(">> *INVITE* " + name + " invites you to join room: " + roomToInvite);
                            targetUser.sendMessage(">> Type '/join " + roomToInvite + "' to accept");
                            sendMessage(">> Invitation sent to " + targetUser.name);
                        } else {
                            sendMessage(">> User ID " + targetUserId + " not found.");
                        }
                    } else {
                        sendMessage(">> Usage: /invite [userID] [roomName]");
                    }
                    break;
                    
                case "createroom":
                    String[] createParts = message.substring(12).split(" ", 3);
                    if (createParts.length >= 1) {
                        String newRoomName = createParts[0].toLowerCase();
                        String description = createParts.length > 1 ? createParts[1] : "Custom room";
                        boolean isPrivate = createParts.length > 2;
                        String password = isPrivate ? createParts[2] : "";
                        
                        ChatRoom existingRoom = getRoom(newRoomName);
                        if (existingRoom == null) {
                            chatRooms.put(newRoomName, new ChatRoom(newRoomName, description, isPrivate, password));
                            messageHistory.put(newRoomName, new ArrayList<>());
                            sendMessage(">> *SUCCESS* Room '" + newRoomName + "' created successfully!");
                            sendMessage(">> Type '/join " + newRoomName + "' to enter");
                            broadcastToAll(">> *NEW ROOM* Available: " + newRoomName + " - " + description);
                            System.out.println(">> " + name + " created room: " + newRoomName);
                        } else {
                            sendMessage(">> *ERROR* Room already exists!");
                        }
                    } else {
                        sendMessage(">> Usage: /createroom [name] [description] [password]");
                    }
                    break;

                case "online":
                    sendMessage("\n>> *Online Users in " + currentRoom + ":*");
                    for (ClientHandler client : activeUsers.values()) {
                        if (client.currentRoom.equals(currentRoom)) {
                            sendMessage(">>    " + client.name + " #" + client.id);
                        }
                    }
                    break;

                case "status":
                    if (!param.isEmpty()) {
                        // Set user status (away, busy, etc.)
                        sendMessage(">> Status set to: *" + param + "*");
                    }
                    break;

                case "help":
                    sendMessage("\n" + "*" + repeatChar('=', 45) + "*");
                    sendMessage("*" + centerText("COMMANDS", 45) + "*");
                    sendMessage("*" + repeatChar('=', 45) + "*");
                    sendMessage("* /rooms          - List all rooms      *");
                    sendMessage("* /join [room]    - Join a room         *");
                    sendMessage("* /online         - See online users    *");
                    sendMessage("* @[id] [msg]     - Private message     *");
                    sendMessage("* /status [text]  - Set status          *");
                    sendMessage("* /quit           - Disconnect          *");
                    if (role.equals("ADMIN") || role.equals("MODERATOR")) {
                        sendMessage("* /kick [id]      - Kick user           *");
                        sendMessage("* /ban [id]       - Ban user            *");
                        sendMessage("* /appeals        - View appeals        *");
                    }
                    sendMessage("*" + repeatChar('=', 45) + "*");
                    break;
                    
                case "appeals":
                    if (role.equals("ADMIN") || role.equals("MODERATOR")) {
                        if (appealRequests.isEmpty()) {
                            sendMessage(">> No pending appeals.");
                        } else {
                            sendMessage("\n" + "*" + repeatChar('=', 45) + "*");
                            sendMessage("*" + centerText("PENDING APPEALS", 45) + "*");
                            sendMessage("*" + repeatChar('=', 45) + "*");
                            for (Map.Entry<String, AppealInfo> entry : appealRequests.entrySet()) {
                                sendMessage("* ID: " + entry.getKey());
                                sendMessage("* Name: " + entry.getValue().name);
                                sendMessage("* Reason: " + entry.getValue().reason);
                                sendMessage("* " + repeatChar('-', 43));
                            }
                            sendMessage("*" + repeatChar('=', 45) + "*\n");
                        }
                    } else {
                        sendMessage(">> Permission denied.");
                    }
                    break;

                default:
                    sendMessage(">> Unknown command. Type /help for commands.");
            }
        }

        private void handlePrivateMessage(String message) {
            int space = message.indexOf(" ");
            if (space != -1) {
                String targetId = message.substring(1, space);
                String msg = message.substring(space + 1);

                ClientHandler client = activeUsers.get(targetId);
                if (client != null) {
                    client.sendMessage(getTimestamp() + " *[Private from " + name + "]*: " + msg);
                    sendMessage(getTimestamp() + " *[Private to " + client.name + "]*: " + msg);
                } else sendMessage(">> User ID not found.");
            }
        }
    }
}