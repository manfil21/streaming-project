# Οδηγίες Εγκατάστασης JAR Βιβλιοθηκών

Πρέπει να κατεβάσετε **7 JAR αρχεία** και να τα βάλετε στον φάκελο `lib/`.

## Βιβλιοθήκη 1: JAVE2 (FFMPEG Wrapper)

### 1a. jave-core-3.5.0.jar
- https://repo1.maven.org/maven2/ws/schild/jave-core/3.5.0/jave-core-3.5.0.jar

### 1b. jave-nativebin (ανάλογα λειτουργικό)
- **Linux 64-bit**: https://repo1.maven.org/maven2/ws/schild/jave-nativebin-linux64/3.5.0/jave-nativebin-linux64-3.5.0.jar
- **Windows 64-bit**: https://repo1.maven.org/maven2/ws/schild/jave-nativebin-win64/3.5.0/jave-nativebin-win64-3.5.0.jar
- **Mac Intel**: https://repo1.maven.org/maven2/ws/schild/jave-nativebin-osx64/3.5.0/jave-nativebin-osx64-3.5.0.jar
- **Mac M1/M2**: https://repo1.maven.org/maven2/ws/schild/jave-nativebin-osxm1/3.5.0/jave-nativebin-osxm1-3.5.0.jar

---

## Βιβλιοθήκη 2: JSpeedTest (Speed Test)

### 2a. jspeedtest-1.32.1.jar
- https://repo1.maven.org/maven2/fr/bmartel/jspeedtest/1.32.1/jspeedtest-1.32.1.jar

### 2b. commons-net-3.6.jar (dependency)
- https://repo1.maven.org/maven2/commons-net/commons-net/3.6/commons-net-3.6.jar

### 2c. httpendec-1.04.jar (dependency)
- https://repo1.maven.org/maven2/fr/bmartel/http-endec/1.04/http-endec-1.04.jar

---

## Βιβλιοθήκη 3: SLF4J (Logging - dependency)

### 3a. slf4j-api-2.0.17.jar
- https://repo1.maven.org/maven2/org/slf4j/slf4j-api/2.0.17/slf4j-api-2.0.17.jar

### 3b. slf4j-simple-2.0.17.jar
- https://repo1.maven.org/maven2/org/slf4j/slf4j-simple/2.0.17/slf4j-simple-2.0.17.jar

---

## Τελικός φάκελος lib/

```
lib/
├── jave-core-3.5.0.jar
├── jave-nativebin-linux64-3.5.0.jar  (ή win64/osx ανάλογα)
├── jspeedtest-1.32.1.jar
├── commons-net-3.6.jar
├── httpendec-1.04.jar
├── slf4j-api-2.0.17.jar
└── slf4j-simple-2.0.17.jar
```

**7 αρχεία** συνολικά.

---

## Γρήγορο κατέβασμα (Linux)

```bash
cd lib/
wget https://repo1.maven.org/maven2/ws/schild/jave-core/3.5.0/jave-core-3.5.0.jar
wget https://repo1.maven.org/maven2/ws/schild/jave-nativebin-linux64/3.5.0/jave-nativebin-linux64-3.5.0.jar
wget https://repo1.maven.org/maven2/fr/bmartel/jspeedtest/1.32.1/jspeedtest-1.32.1.jar
wget https://repo1.maven.org/maven2/commons-net/commons-net/3.6/commons-net-3.6.jar
wget https://repo1.maven.org/maven2/fr/bmartel/http-endec/1.04/http-endec-1.04.jar
wget https://repo1.maven.org/maven2/org/slf4j/slf4j-api/2.0.17/slf4j-api-2.0.17.jar
wget https://repo1.maven.org/maven2/org/slf4j/slf4j-simple/2.0.17/slf4j-simple-2.0.17.jar
cd ..
```

## Έλεγχος

```bash
./run.sh build
```

Αν δειτε "Build επιτυχής!" είστε έτοιμος!
