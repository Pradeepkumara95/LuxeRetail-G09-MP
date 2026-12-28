package com.luxeretail.order.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Configures a Eureka load-balanced RestTemplate so calls to
 * http://inventory-service/... resolve dynamically via Eureka Discovery.
 */
@Configuration
public class RestClientConfig {

    @Bean
    @LoadBalanced
    public RestTemplate loadBalancedRestTemplate() {
        SimpleClientHttpRequestFactory factory =
        new SimpleClientHttpRequestFactory();

factory.setConnectTimeout(5000);
factory.setReadTimeout(10000);

return new RestTemplate(factory);
    }
}
