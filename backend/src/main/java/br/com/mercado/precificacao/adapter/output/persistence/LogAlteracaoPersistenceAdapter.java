package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.entity.LogAlteracaoJpaEntity;
import br.com.mercado.precificacao.adapter.output.persistence.repository.LogAlteracaoJpaRepository;
import br.com.mercado.precificacao.adapter.output.persistence.repository.LogAlteracaoSpecification;
import br.com.mercado.precificacao.core.model.FiltroLogs;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.PaginaLogs;
import br.com.mercado.precificacao.port.output.ConsultarLogsAlteracaoOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarLogAlteracaoOutputPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class LogAlteracaoPersistenceAdapter
        implements RegistrarLogAlteracaoOutputPort, ConsultarLogsAlteracaoOutputPort {
    private static final Logger log = LoggerFactory.getLogger(LogAlteracaoPersistenceAdapter.class);
    private static final Sort ORDEM = Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id"));

    private final LogAlteracaoJpaRepository repository;

    public LogAlteracaoPersistenceAdapter(LogAlteracaoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void registrar(List<LogAlteracao> logs) {
        repository.saveAll(logs.stream().map(LogAlteracaoPersistenceAdapter::toEntity).toList());
        if (logs.isEmpty()) {
            return;
        }
        LogAlteracao primeira = logs.get(0);
        log.info("Registradas {} linhas de auditoria acao={} produto={}", logs.size(), primeira.acao(),
                primeira.codigoProduto());
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaLogs consultar(FiltroLogs filtro) {
        Page<LogAlteracaoJpaEntity> pagina = repository.findAll(
                LogAlteracaoSpecification.de(filtro), PageRequest.of(filtro.pagina(), filtro.tamanho(), ORDEM));
        return new PaginaLogs(
                pagina.getContent().stream().map(LogAlteracaoPersistenceAdapter::toDomain).toList(),
                pagina.getNumber(), pagina.getSize(), pagina.getTotalElements(), pagina.getTotalPages());
    }

    private static LogAlteracaoJpaEntity toEntity(LogAlteracao logAlteracao) {
        return new LogAlteracaoJpaEntity(logAlteracao.dataHora(), logAlteracao.usuario(), logAlteracao.tabela(),
                logAlteracao.codigoProduto(), logAlteracao.descricaoProduto(), logAlteracao.acao(),
                logAlteracao.campo(), logAlteracao.valorAntigo(), logAlteracao.valorNovo());
    }

    private static LogAlteracao toDomain(LogAlteracaoJpaEntity entity) {
        return new LogAlteracao(entity.getId(), entity.getDataHora(), entity.getUsuario(), entity.getTabela(),
                entity.getCodigoProduto(), entity.getDescricaoProduto(), entity.getAcao(), entity.getCampo(),
                entity.getValorAntigo(), entity.getValorNovo());
    }
}
