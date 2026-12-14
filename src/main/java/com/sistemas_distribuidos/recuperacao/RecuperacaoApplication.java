package com.sistemas_distribuidos.recuperacao;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class RecuperacaoApplication {

	public static void main(String[] args) {
		SpringApplication.run(RecuperacaoApplication.class, args);
	}

}
