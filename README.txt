
Java Multiroom Chat System
Professional Java chat application with multi-threaded server and Swing GUI client. 
Features multi-room support, user authentication, ban management with appeals, 
private messaging, and persistent chat history.

Quick Start

# Server
cd server
javac ChatServer_v002.java
java ChatServer_v002

# Client

javac ChatClient_v002.java
java ChatClient_v002

# Features

Multi-room chat with room creation

User authentication (login/signup)

Ban management with appeal system

Private messaging between users

Moderation tools (kick, ban, mute, warn)

Persistent chat history

Swing GUI with dark theme

Unlimited concurrent users

# Basic Commands
/rooms - List available rooms

/join [room] - Join room

/createroom [name] - Create room

@[userID] [msg] - Private message

/kick [userID] - Kick user (admin)

/ban [userID] - Ban user (admin)

/appeals - View appeals (admin)

Requirements
Java JDK 17+

Port 5000 available

Project Structure
text
├── client/ChatClient_v002.java
├── server/ChatServer_v002.java
└── README.md