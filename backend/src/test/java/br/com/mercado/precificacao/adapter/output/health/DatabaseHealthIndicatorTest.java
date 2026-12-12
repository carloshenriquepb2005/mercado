package br.com.mercado.precificacao.adapter.output.health;

import br.com.mercado.precificacao.util.CapturaLog;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatabaseHealthIndicatorTest {
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final DatabaseHealthIndicator indicador = new DatabaseHealthIndicator(jdbcTemplate);

    @Test
    void deveEstarNoArQuandoOBancoResponde() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(1);

        try (CapturaLog captura = CapturaLog.de(DatabaseHealthIndicator.class)) {
            assertThat(indicador.health().getStatus()).isEqualTo(Status.UP);
            assertThat(captura.eventos()).isEmpty();
        }
    }

    @Test
    void deveRegistrarACausaSemAMensagemDoDriverQuandoOBancoNaoResponde() {
        var recusada = new SQLException("Access denied for user 'root'@'10.0.0.9' (using password: YES)",
                "28000", 1045);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class)))
                .thenThrow(new CannotGetJdbcConnectionException("Failed to obtain JDBC Connection", recusada));

        try (CapturaLog captura = CapturaLog.de(DatabaseHealthIndicator.class)) {
            assertThat(indicador.health().getStatus()).isEqualTo(Status.DOWN);

            assertThat(captura.texto()).contains("Banco legado indisponível: CannotGetJdbcConnectionException",
                    "sqlState=28000", "codigoErro=1045");
            assertThat(captura.texto()).doesNotContain("root", "10.0.0.9", "using password");
        }
    }
}
