package com.sisdis.ipanalyzer.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String LLM_QUEUE = "llm.analysis.queue";
    public static final String LLM_EXCHANGE = "llm.exchange";
    public static final String LLM_ROUTING_KEY = "llm.routing.key";

    @Bean
    public Queue llmQueue() {
        return new Queue(LLM_QUEUE, true);
    }

    @Bean
    public DirectExchange llmExchange() {
        return new DirectExchange(LLM_EXCHANGE);
    }

    @Bean
    public Binding llmBinding(Queue llmQueue, DirectExchange llmExchange) {
        return BindingBuilder.bind(llmQueue).to(llmExchange).with(LLM_ROUTING_KEY);
    }
}
