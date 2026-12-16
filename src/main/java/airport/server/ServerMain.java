package airport.server;

import airport.server.database.DatabaseConnection;
import airport.server.database.SeedData;
import airport.server.http.Routes;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public class ServerMain {
    public static void main(String[] args) throws IOException {
        for (String arg : args) {
            if ("--reset-demo".equals(arg)) {
                DatabaseConnection.deleteDatabaseFile();
            }
        }
        DatabaseConnection.initializeDatabase();
        SeedData.ensureDemoData();
        System.out.println("База данных готова");

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/api", Routes.build());
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("Сервер запущен на порту 8080");
    }
}
