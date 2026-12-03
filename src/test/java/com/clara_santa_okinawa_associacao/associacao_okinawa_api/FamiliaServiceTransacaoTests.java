package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.endereco.EnderecoRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.familia.FamiliaComEnderecoRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Endereco;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.EnderecoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FamiliaService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

@ExtendWith(MockitoExtension.class)
class FamiliaServiceTransacaoTests {

    @Mock
    private EnderecoRepository enderecos;

    @Mock
    private FamiliaRepository familias;

    @Mock
    private PlatformTransactionManager transacoes;

    @Mock
    private TransactionStatus status;

    @Test
    @DisplayName("Deve confirmar a transação depois de salvar o endereço e a família")
    void deveConfirmarTransacaoAposSalvarEnderecoEFamilia() {
        Mockito.when(transacoes.getTransaction(Mockito.any())).thenReturn(status);
        Mockito.when(enderecos.save(Mockito.any(Endereco.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        Mockito.when(familias.saveAndFlush(Mockito.any(Familia.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));
        FamiliaService familiaService = servicoComTransacao();

        familiaService.cadastrarComEndereco(pedido());

        InOrder ordem = Mockito.inOrder(enderecos, familias, transacoes);
        ordem.verify(enderecos).save(Mockito.any(Endereco.class));
        ordem.verify(familias).saveAndFlush(Mockito.any(Familia.class));
        ordem.verify(transacoes).commit(status);
        Mockito.verify(transacoes, Mockito.never()).rollback(Mockito.any());
    }

    @Test
    @DisplayName("Deve pedir rollback quando o salvamento da família falhar")
    void devePedirRollbackQuandoSalvarFamiliaFalhar() {
        Mockito.when(transacoes.getTransaction(Mockito.any())).thenReturn(status);
        Mockito.when(enderecos.save(Mockito.any(Endereco.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        Mockito.when(familias.saveAndFlush(Mockito.any(Familia.class))).thenAnswer(invocacao -> {
            throw new IllegalStateException("Falha de persistência");
        });
        FamiliaService familiaService = servicoComTransacao();
        FamiliaComEnderecoRequest pedido = pedido();

        Assertions.assertThrows(IllegalStateException.class, () -> familiaService.cadastrarComEndereco(pedido));

        Mockito.verify(transacoes).rollback(status);
        Mockito.verify(transacoes, Mockito.never()).commit(Mockito.any());
    }

    private FamiliaService servicoComTransacao() {
        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(transacoes);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());

        ProxyFactory proxy = new ProxyFactory(new FamiliaService(enderecos, familias));
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(interceptor);
        return (FamiliaService) proxy.getProxy();
    }

    private FamiliaComEnderecoRequest pedido() {
        return new FamiliaComEnderecoRequest("Takara",
                new EnderecoRequest("Rua A", "Bairro", "São Paulo", "10", "SP", "01504-001", null));
    }
}
