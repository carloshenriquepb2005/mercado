package br.com.mercado.precificacao.port.input;

public interface RenovarLicencaInputPort {
    /**
     * Renova a licença no servidor de licenças. Sem forcar, só renova quando a última emissão tem
     * mais de 6 horas. Devolve true quando um token novo foi gravado.
     */
    boolean executar(boolean forcar);
}
