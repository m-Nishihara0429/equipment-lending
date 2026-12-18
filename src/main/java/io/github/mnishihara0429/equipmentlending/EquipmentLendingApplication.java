package io.github.mnishihara0429.equipmentlending;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan // @ConfigurationProperties の付いたクラス（InitialAdminProperties など）を読み込む
public class EquipmentLendingApplication {

	public static void main(String[] args) {
		SpringApplication.run(EquipmentLendingApplication.class, args);
	}

}
