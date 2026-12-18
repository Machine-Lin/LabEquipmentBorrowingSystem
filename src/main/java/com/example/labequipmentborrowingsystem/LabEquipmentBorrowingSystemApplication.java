package com.example.labequipmentborrowingsystem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LabEquipmentBorrowingSystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(LabEquipmentBorrowingSystemApplication.class, args);
    }

}