package br.com.allypay.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Habilita o processamento assíncrono (@Async). Usado para enviar notificações push fora da thread
 * da requisição — o envio ao FCM não deve segurar a resposta HTTP nem atrapalhar a operação de negócio.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
