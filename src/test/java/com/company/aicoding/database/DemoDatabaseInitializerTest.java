package com.company.aicoding.database;

import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.Assert.assertEquals;

public class DemoDatabaseInitializerTest {
    @Test
    public void createsSampleLeaveData() throws Exception {
        String url = "jdbc:h2:mem:demo_test;DB_CLOSE_DELAY=-1";
        DemoDatabaseInitializer.ensureDatabase(url);
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM employee_leave")) {
            resultSet.next();
            assertEquals(3, resultSet.getInt(1));
        }
    }
}
