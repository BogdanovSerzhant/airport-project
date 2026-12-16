package airport.server;

import airport.server.database.DatabaseConnection;

public class ServerMain {
    public static void main(String[] args) {
        for (String arg : args) {
            if ("--reset-demo".equals(arg)) {
                DatabaseConnection.deleteDatabaseFile();
            }
        }
        DatabaseConnection.initializeDatabase();
        System.out.println("База данных готова");
    }
}
