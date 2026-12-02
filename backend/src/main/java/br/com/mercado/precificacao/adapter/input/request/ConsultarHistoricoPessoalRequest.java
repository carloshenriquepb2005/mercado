package br.com.mercado.precificacao.adapter.input.request;

import br.com.mercado.precificacao.core.model.AcaoLog;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Credenciais do usuário mais os mesmos filtros opcionais da consulta do administrador. Não existe filtro por
 * usuário: o histórico é sempre o do usuário autenticado.
 *
 * @param busca texto livre procurado no código e na descrição do produto
 */
public record ConsultarHistoricoPessoalRequest(
        @NotNull(message = "Informe as credenciais do usuário.")
        @Valid
        CredenciaisUsuarioRequest usuario,
        LocalDate dataInicial,
        LocalTime horaInicial,
        LocalDate dataFinal,
        LocalTime horaFinal,
        String busca,
        AcaoLog acao,
        Integer pagina,
        Integer tamanho
) {
}
