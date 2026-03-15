package server;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;


public class LoadBalancer {
    private static final Logger logger = Logger.getLogger(LoadBalancer.class.getName());

    private int listenPort;
    private List<ServerNode> servers;
    private AtomicInteger nextServer;
    private ServerSocket serverSocket;
    private boolean running;

    
    public static class ServerNode {
        private String host;
        private int port;
        private int activeConnections;
        private boolean alive;

        public ServerNode(String host, int port) {
            this.host = host;
            this.port = port;
            this.activeConnections = 0;
            this.alive = true;
        }

        public String getHost() { return host; }
        public int getPort() { return port; }
        public int getActiveConnections() { return activeConnections; }
        public boolean isAlive() { return alive; }

        public synchronized void incrementConnections() { activeConnections++; }
        public synchronized void decrementConnections() { activeConnections--; }
        public void setAlive(boolean alive) { this.alive = alive; }

        @Override
        public String toString() {
            return host + ":" + port + " (connections=" + activeConnections
                    + ", alive=" + alive + ")";
        }
    }

    public LoadBalancer(int listenPort) {
        this.listenPort = listenPort;
        this.servers = new CopyOnWriteArrayList<>();
        this.nextServer = new AtomicInteger(0);
        this.running = false;
    }

    
    public void addServer(String host, int port) {
        ServerNode node = new ServerNode(host, port);
        servers.add(node);
        logger.info("Προστέθηκε server: " + node);
    }

    
    public void start() {
        running = true;

        
        Thread healthCheckThread = new Thread(this::healthCheckLoop);
        healthCheckThread.setDaemon(true);
        healthCheckThread.start();

        
        try {
            serverSocket = new ServerSocket(listenPort);
            logger.info("Load Balancer ξεκίνησε στο port " + listenPort);
            logger.info("Backend servers: " + servers.size());

            while (running) {
                Socket clientSocket = serverSocket.accept();
                logger.info("Νέα σύνδεση: "
                        + clientSocket.getInetAddress().getHostAddress());

                
                ServerNode target = getNextAvailableServer();
                if (target == null) {
                    logger.warning("Κανένας διαθέσιμος server!");
                    PrintWriter out = new PrintWriter(
                            clientSocket.getOutputStream(), true);
                    out.println("ERROR|Δεν υπάρχει διαθέσιμος server");
                    clientSocket.close();
                    continue;
                }

                
                Thread proxyThread = new Thread(
                        () -> proxyConnection(clientSocket, target));
                proxyThread.setDaemon(true);
                proxyThread.start();
            }

        } catch (IOException e) {
            if (running) {
                logger.severe("Load Balancer σφάλμα: " + e.getMessage());
            }
        }
    }

    
    private ServerNode getNextAvailableServer() {
        int attempts = 0;
        while (attempts < servers.size()) {
            int idx = nextServer.getAndIncrement() % servers.size();
            ServerNode node = servers.get(idx);
            if (node.isAlive()) {
                return node;
            }
            attempts++;
        }
        return null; 
    }

    
    private void proxyConnection(Socket clientSocket, ServerNode target) {
        target.incrementConnections();
        logger.info("Προώθηση στον " + target + " ...");

        try {
            Socket serverSocket = new Socket(target.getHost(), target.getPort());

            
            Thread c2s = new Thread(() -> forwardData(
                    clientSocket, serverSocket, "Client->Server"));
            c2s.setDaemon(true);
            c2s.start();

            
            forwardData(serverSocket, clientSocket, "Server->Client");

            c2s.join(1000);

            serverSocket.close();
            clientSocket.close();

        } catch (Exception e) {
            logger.warning("Proxy σφάλμα: " + e.getMessage());
        } finally {
            target.decrementConnections();
        }
    }

    
    private void forwardData(Socket from, Socket to, String label) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
                out.flush();
            }
        } catch (IOException e) {
            logger.fine(label + " τερματίστηκε: " + e.getMessage());
        }
    }

    
    private void healthCheckLoop() {
        while (running) {
            for (ServerNode node : servers) {
                boolean reachable = checkServer(node);
                if (node.isAlive() != reachable) {
                    node.setAlive(reachable);
                    logger.info("Server " + node.getHost() + ":" + node.getPort()
                            + " -> " + (reachable ? "ALIVE" : "DOWN"));
                }
            }
            try {
                Thread.sleep(5000); // Check κάθε 5 δευτερόλεπτα
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    
    private boolean checkServer(ServerNode node) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(node.getHost(), node.getPort()), 2000);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    
    public void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException e) {
            
        }
        logger.info("Load Balancer σταμάτησε.");
    }

    public List<ServerNode> getServers() {
        return Collections.unmodifiableList(servers);
    }

   
    public static void main(String[] args) {
        int port = 4999;
        LoadBalancer lb = new LoadBalancer(port);

        
        lb.addServer("127.0.0.1", 5000);
        lb.addServer("127.0.0.1", 5001);

        if (args.length >= 2) {
            
            lb.servers.clear();
            for (int i = 0; i < args.length; i += 2) {
                lb.addServer(args[i], Integer.parseInt(args[i + 1]));
            }
        }

        lb.start();
    }
}
