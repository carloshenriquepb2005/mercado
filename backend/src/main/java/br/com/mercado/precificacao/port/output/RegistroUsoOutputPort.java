package br.com.mercado.precificacao.port.output;

import java.time.LocalDate;
import java.util.Map;

/** Contagem local de logins por dia, enviada ao servidor de licenças na renovação (seção 18). */
public interface RegistroUsoOutputPort {
    /** Soma um login ao dia. É estatística: uma falha ao gravar nunca é propagada. */
    void registrarLogin(LocalDate dia);

    /** Os totais guardados (últimos 31 dias); vazio se não houver ou se a leitura falhar. */
    Map<LocalDate, Integer> loginsPorDia();
}
