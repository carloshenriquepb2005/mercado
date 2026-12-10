package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.repository.SenhaCaixaJpaRepository;
import br.com.mercado.precificacao.adapter.output.persistence.repository.UsuarioJpaRepository;
import br.com.mercado.precificacao.port.output.ValidarSenhaCaixaOutputPort;
import br.com.mercado.precificacao.port.output.VerificarUsuarioReferenciaOutputPort;
import org.springframework.stereotype.Component;

import java.nio.charset.Charset;

@Component
public class ConfiguracaoPersistenceAdapter implements VerificarUsuarioReferenciaOutputPort,
        ValidarSenhaCaixaOutputPort {
    /** O "latin1" do MySQL corresponde ao windows-1252 do Java. */
    private static final Charset CHARSET_LEGADO = Charset.forName("windows-1252");

    private final UsuarioJpaRepository usuarioRepository;
    private final SenhaCaixaJpaRepository senhaCaixaRepository;

    public ConfiguracaoPersistenceAdapter(UsuarioJpaRepository usuarioRepository,
                                           SenhaCaixaJpaRepository senhaCaixaRepository) {
        this.usuarioRepository = usuarioRepository;
        this.senhaCaixaRepository = senhaCaixaRepository;
    }

    @Override
    public boolean existePorNome(String nome) {
        return usuarioRepository.existsByNomeIgnoreCase(nome);
    }

    @Override
    public boolean existePorSenha(String senha) {
        // Um caractere fora do latin1 viraria "?" na conversão e poderia coincidir com um "?" gravado.
        return CHARSET_LEGADO.newEncoder().canEncode(senha) && senhaCaixaRepository.contarPorSenhaExata(senha) > 0;
    }
}
