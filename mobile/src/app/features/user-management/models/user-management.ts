export interface PerfilAcesso {
  id: number;
  descricao: string;
}

export interface AdminCredentials {
  username: string;
  password: string;
}

export interface Usuario {
  codigo: number;
  nome: string;
  perfil: number;
}

export interface CadastrarUsuarioRequest {
  nome: string;
  senha: string;
  perfil: number;
  administrador: AdminCredentials;
}

export interface EditarUsuarioRequest {
  /** Vazia ou ausente mantém a senha atual. */
  senha?: string;
  perfil: number;
  administrador: AdminCredentials;
}
