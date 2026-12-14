package io.github.snipperxx.periodclaims;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PeriodClaimsApplication {

    public static void main(String[] args) {
        SpringApplication.run(PeriodClaimsApplication.class, args);
    }
}
