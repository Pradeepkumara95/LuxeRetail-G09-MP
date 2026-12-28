
package com.luxeretail.order;

// Imports required for starting the Spring Boot application
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Imports the service discovery functionality
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Main entry point of the Order Microservice.
 * Supports Eureka service discovery.
 * The Order Service also uses AWS SQS for message-based communication.
 */

// Enables auto-configuration and component scanning
@SpringBootApplication

// Enables service registration and discovery through Eureka
@EnableDiscoveryClient
public class OrderServiceApplication {

    // Main method - starting point of the application
    public static void main(String[] args) {

        // Starts the Spring Boot application and embedded web server
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
