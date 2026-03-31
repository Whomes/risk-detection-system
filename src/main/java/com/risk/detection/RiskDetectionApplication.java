package com.risk.detection;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 交易风险实时检测系统 - 启动类
 */
@SpringBootApplication
@MapperScan("com.risk.detection.dao")
@EnableAsync
@EnableScheduling
public class RiskDetectionApplication {

    public static void main(String[] args) {
        SpringApplication.run(RiskDetectionApplication.class, args);
    }
}
