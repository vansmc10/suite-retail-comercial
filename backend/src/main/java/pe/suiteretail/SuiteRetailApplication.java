package pe.suiteretail;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SuiteRetailApplication {
    public static void main(String[] args) {
        SpringApplication.run(SuiteRetailApplication.class, args);
    }
}
