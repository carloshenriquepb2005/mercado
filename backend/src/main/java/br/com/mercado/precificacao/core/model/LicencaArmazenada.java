package br.com.mercado.precificacao.core.model;

import java.time.Instant;

/** O token assinado e o maior horário de emissão já visto, usado para detectar relógio atrasado. */
public record LicencaArmazenada(String token, Instant maiorEmitidoEm) {
}
