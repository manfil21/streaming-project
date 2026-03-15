#!/bin/bash
# ============================================
# Streaming Video Project - Build & Run Script
# ============================================

SRC_DIR="src"
OUT_DIR="out"
LIB_DIR="lib"
VIDEOS_DIR="videos"

mkdir -p "$OUT_DIR"
mkdir -p "$VIDEOS_DIR"
mkdir -p "$LIB_DIR"

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m'

# Ασφαλής εύρεση JARs
shopt -s nullglob
JARS=("$LIB_DIR"/*.jar)
shopt -u nullglob

if [ ${#JARS[@]} -gt 0 ]; then
    LIB_CP=$(IFS=:; echo "${JARS[*]}")
else
    LIB_CP=""
fi

# Full classpath
if [ -n "$LIB_CP" ]; then
    CP="$OUT_DIR:$LIB_CP"
else
    CP="$OUT_DIR"
fi

echo -e "${GREEN}=== Streaming Video Project ===${NC}"

case "$1" in
    build)
        echo -e "${YELLOW}Μεταγλώττιση...${NC}"
        find "$SRC_DIR" -name "*.java" > sources.txt

        if [ -n "$LIB_CP" ]; then
            javac -cp "$LIB_CP" -d "$OUT_DIR" @sources.txt
        else
            echo -e "${RED}ΠΡΟΣΟΧΗ: Δεν βρέθηκαν JAR αρχεία στο lib/ !${NC}"
            echo -e "${RED}Βάλτε τα JAR αρχεία στον φάκελο lib/ πρώτα.${NC}"
            rm -f sources.txt
            exit 1
        fi

        if [ $? -eq 0 ]; then
            echo -e "${GREEN}Build επιτυχής!${NC}"
            rm -f sources.txt
        else
            echo -e "${RED}Build απέτυχε!${NC}"
            rm -f sources.txt
            exit 1
        fi
        ;;

    server)
        echo -e "${YELLOW}Εκκίνηση Server...${NC}"
        java -cp "$CP" server.ServerGUI
        ;;

    client)
        echo -e "${YELLOW}Εκκίνηση Client...${NC}"
        java -cp "$CP" client.ClientGUI
        ;;

    loadbalancer)
        echo -e "${YELLOW}Εκκίνηση Load Balancer...${NC}"
        java -cp "$CP" server.LoadBalancer "${@:2}"
        ;;

    clean)
        echo -e "${YELLOW}Καθαρισμός...${NC}"
        rm -rf "$OUT_DIR"
        rm -f sources.txt server.log client.log
        echo -e "${GREEN}Καθαρισμός ολοκληρώθηκε.${NC}"
        ;;

    all)
        echo -e "${YELLOW}Build + Εκκίνηση Server...${NC}"
        "$0" build || exit 1
        java -cp "$CP" server.ServerGUI &
        echo -e "${GREEN}Ο Server ξεκίνησε.${NC}"
        echo -e "${YELLOW}ΠΕΡΙΜΕΝΕ να ολοκληρωθεί η σάρωση/προετοιμασία βίντεο και μετά τρέξε:${NC}"
        echo -e "${GREEN}./run.sh client${NC}"
        ;;

    *)
        echo "Χρήση: $0 {build|server|client|loadbalancer|clean|all}"
        echo ""
        echo "  build        - Μεταγλώττιση project"
        echo "  server       - Εκκίνηση Server με GUI"
        echo "  client       - Εκκίνηση Client με GUI"
        echo "  loadbalancer - Εκκίνηση Load Balancer"
        echo "  clean        - Καθαρισμός"
        echo "  all          - Build + εκκίνηση Server"
        echo ""
        echo "ΣΗΜΑΝΤΙΚΟ: Βεβαιωθείτε ότι υπάρχουν τα JAR αρχεία στο lib/"
        ;;
esac
