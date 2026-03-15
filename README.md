# Streaming Video System - Client/Server

## Πολυμέσα και Πολυμεσικές Επικοινωνίες 2025-26

---

## Περιγραφή

Σύστημα streaming video με μοντέλο Client-Server σε Java. Υποστηρίζει:

- **Streaming Server**: Σάρωση/μετατροπή βίντεο με FFMPEG, εξυπηρέτηση clients
- **Streaming Client**: Speed test, επιλογή βίντεο, αναπαραγωγή μέσω FFMPEG
- **Multi-threading**: Πολλαπλοί clients ταυτόχρονα
- **3 πρωτόκολλα**: TCP, UDP, RTP/UDP
- **Adaptive streaming**: Επιλογή ανάλυσης βάσει bandwidth
- **Load Balancer**: Round-robin κατανομή σε πολλαπλούς servers
- **GUI**: Swing interface για Server & Client
- **Logging**: Java Logger σε αρχεία
- **SSL/TLS**: Κρυπτογραφημένη επικοινωνία (προαιρετικά)

## Απαιτήσεις

- **Java JDK 8+**
- **JAR βιβλιοθήκες** στον φάκελο `lib/` (βλ. INSTALL_JARS.md)
  - JAVE2 3.5.0 (ενσωματωμένο FFMPEG, δεν χρειάζεται ξεχωριστή εγκατάσταση)
  - JSpeedTest 1.32.1 (speed test βιβλιοθήκη)
- Αρχεία βίντεο στον φάκελο `videos/` (samples από δωρεάν-νόμιμες πηγές)

## Δομή Project

```
streaming-project/
├── src/
│   ├── common/
│   │   ├── VideoFile.java          # Μοντέλο αρχείου βίντεο
│   │   ├── ProtocolUtils.java      # Κοινές σταθερές, πίνακας bitrate
│   │   ├── SSLConfig.java          # SSL/TLS ρυθμίσεις
│   │   └── SessionStats.java       # Καταγραφή στατιστικών ανά session
│   ├── server/
│   │   ├── StreamingServer.java    # Κεντρική κλάση server
│   │   ├── ClientHandler.java      # Thread handler ανά client
│   │   ├── VideoManager.java       # Σάρωση/μετατροπή βίντεο (JAVE2)
│   │   ├── LoadBalancer.java       # Load balancer (round-robin)
│   │   └── ServerGUI.java          # Swing GUI server
│   └── client/
│       ├── StreamingClient.java    # Κεντρική κλάση client
│       ├── SpeedTestManager.java   # Speed test (JSpeedTest)
│       ├── MediaPlayer.java        # Αναπαραγωγή/εγγραφή βίντεο
│       └── ClientGUI.java          # Swing GUI client
├── lib/                            # JAR βιβλιοθήκες (βλ. INSTALL_JARS.md)
├── videos/                         # Φάκελος βίντεο
├── run.sh                          # Build/Run script (Linux/Mac)
├── run.bat                         # Build/Run script (Windows)
├── INSTALL_JARS.md                 # Οδηγίες εγκατάστασης JARs
└── README.md
```

## Build & Εκτέλεση

### Linux/Mac
```bash
chmod +x run.sh
./run.sh build          # Μεταγλώττιση
./run.sh server         # Εκκίνηση Server
./run.sh client         # Εκκίνηση Client (σε νέο terminal)
./run.sh loadbalancer   # Εκκίνηση Load Balancer (προαιρετικά)
./run.sh all            # Build + εκκίνηση Server & Client
```

### Windows
```bat
run.bat build
run.bat server
run.bat client
```

### Manual Build
```bash
mkdir -p out
javac -d out src/common/*.java src/server/*.java src/client/*.java
java -cp out server.ServerGUI
java -cp out client.ClientGUI
```

## Χρήση

1. Τοποθετήστε αρχεία βίντεο στον φάκελο `videos/`
   - Μορφή ονομασίας: `MovieName-Resolution.format` (π.χ. `Forrest_Gump-720p.mkv`)
2. Εκκινήστε τον **Server** (πατήστε "Εκκίνηση")
3. Εκκινήστε τον **Client**
4. Στον Client:
   - Πατήστε **"Σύνδεση"** (ή αλλάξτε host/port)
   - Εκτελέστε **Speed Test** ή ορίστε manual speed
   - Επιλέξτε **format** και πατήστε **"Λήψη Λίστας"**
   - Επιλέξτε **βίντεο** και πατήστε **"Play"**

## Πίνακας YouTube Resolutions & Bitrates

| Ανάλυση | Dimensions  | Maximum  | Recommended | Minimum |
|---------|-------------|----------|-------------|---------|
| 240p    | 426×240     | 700 Kbps | 400 Kbps   | 300 Kbps|
| 360p    | 640×360     | 1000 Kbps| 750 Kbps   | 400 Kbps|
| 480p    | 854×480     | 2000 Kbps| 1000 Kbps  | 500 Kbps|
| 720p    | 1280×720    | 4000 Kbps| 2500 Kbps  | 1500 Kbps|
| 1080p   | 1920×1080   | 6000 Kbps| 4500 Kbps  | 3000 Kbps|

## Αυτόματη Επιλογή Πρωτοκόλλου

| Ανάλυση    | Πρωτόκολλο |
|------------|------------|
| 240p       | TCP        |
| 360p, 480p | UDP        |
| 720p, 1080p| RTP/UDP    |
