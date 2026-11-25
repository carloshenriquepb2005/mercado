export interface PerfilAcesso {
  id: number;
  descricao: string;
}

export interface CadastrarUsuarioRequest {
  nome: string;
  senha: string;
  perfil: number;
  administrador: { username: string; password: string };
}

export interface UsuarioCadastrado {
  codigo: number;
  nome: string;
  perfil: number;
}
