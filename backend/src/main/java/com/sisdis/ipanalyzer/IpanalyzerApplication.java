package com.sisdis.ipanalyzer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class IpanalyzerApplication {

    public static void main(String[] args) {
        SpringApplication.run(IpanalyzerApplication.class, args);
    }
}
