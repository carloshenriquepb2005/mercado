package br.com.mercado.precificacao.core.service;

import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.core.model.Usuario;

import java.nio.charset.Charset;
import java.util.List;
import java.util.Locale;

public final class UsuarioService {
    private static final int PERFIL_ADMINISTRADOR = 3;
    private static final int NOME_MAXIMO = 15;
    private static final int SENHA_MAXIMA = 10;
    // O "latin1" do MySQL corresponde ao windows-1252 do Java.
    private static final Charset CHARSET_LEGADO = Charset.forName("windows-1252");

    public boolean ehAdministrador(Usuario usuario) {
        return usuario.perfil() == PERFIL_ADMINISTRADOR;
    }

    public String validarNome(String nome) {
        // O nome é sempre gravado em maiúsculas; a conversão vem antes das checagens porque pode
        // alterar o tamanho ("ß" vira "SS") ou sair do latin1 ("µ" vira "Μ" grego).
        String valor = nome == null ? "" : nome.trim().toUpperCase(Locale.ROOT);
        if (valor.isEmpty()) {
            throw new UsuarioInvalidoException("O nome é obrigatório.");
        }
        if (valor.length() > NOME_MAXIMO) {
            throw new UsuarioInvalidoException("O nome deve ter no máximo 15 caracteres.");
        }
        validarCaracteres(valor, "O nome");
        return valor;
    }

    public String validarSenha(String senha) {
        if (senha == null || senha.isBlank()) {
            throw new UsuarioInvalidoException("A senha é obrigatória.");
        }
        if (senha.length() > SENHA_MAXIMA) {
            throw new UsuarioInvalidoException("A senha deve ter no máximo 10 caracteres.");
        }
        // SENHA é CHAR no legado: espaços no fim somem ao gravar, e o login exige a senha exata.
        if (!senha.equals(senha.strip())) {
            throw new UsuarioInvalidoException("A senha não pode começar nem terminar com espaço.");
        }
        validarCaracteres(senha, "A senha");
        return senha;
    }

    /** Na edição, senha nula ou vazia significa "manter a atual" e devolve nulo. */
    public String validarSenhaEdicao(String senha) {
        if (senha == null || senha.isEmpty()) {
            return null;
        }
        return validarSenha(senha);
    }

    public void validarPerfilExistente(int perfil, List<PerfilAcesso> perfisDisponiveis) {
        if (perfisDisponiveis.stream().noneMatch(perfilAcesso -> perfilAcesso.id() == perfil)) {
            throw new UsuarioInvalidoException("O perfil informado não existe.");
        }
    }

    /** O administrador pode trocar a própria senha, mas não o próprio perfil. */
    public boolean alteraProprioPerfil(Usuario administrador, Usuario alvo, int novoPerfil) {
        return administrador.codigo().equals(alvo.codigo()) && novoPerfil != alvo.perfil();
    }

    public int validarPerfil(Integer perfil) {
        if (perfil == null) {
            throw new UsuarioInvalidoException("O perfil é obrigatório.");
        }
        return perfil;
    }

    private static void validarCaracteres(String valor, String rotulo) {
        if (!CHARSET_LEGADO.newEncoder().canEncode(valor)) {
            throw new UsuarioInvalidoException(rotulo + " contém caracteres não suportados.");
        }
    }
}
