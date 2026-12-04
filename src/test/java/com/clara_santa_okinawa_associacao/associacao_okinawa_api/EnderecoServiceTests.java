package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.endereco.EnderecoRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.endereco.EnderecoResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Endereco;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.EnderecoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.EnderecoService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EnderecoServiceTests {

    @Mock
    private EnderecoRepository enderecoRepository;

    @InjectMocks
    private EnderecoService enderecoService;

    @Test
    @DisplayName("Deve salvar o endereço normalizado e retornar o ID")
    void deveSalvarEnderecoNormalizadoERetornarId() {
        EnderecoRequest pedido = new EnderecoRequest(
                " Rua das Flores ", " Liberdade ", " São Paulo ", " 245 ", "sp", "01504-001", " Casa 2 ");
        Mockito.when(enderecoRepository.save(Mockito.any(Endereco.class))).thenAnswer(invocacao -> {
            Endereco endereco = invocacao.getArgument(0);
            Assertions.assertEquals("Rua das Flores", endereco.getRua());
            Assertions.assertEquals("Liberdade", endereco.getBairro());
            Assertions.assertEquals("São Paulo", endereco.getCidade());
            Assertions.assertEquals("245", endereco.getNumero());
            Assertions.assertEquals("SP", endereco.getUf());
            Assertions.assertEquals("01504-001", endereco.getCep());
            Assertions.assertEquals("Casa 2", endereco.getComplemento());
            endereco.setId(42);
            return endereco;
        });

        EnderecoResponse resposta = enderecoService.cadastrar(pedido);

        Assertions.assertEquals(42, resposta.id());
        Mockito.verify(enderecoRepository).save(Mockito.any(Endereco.class));
    }

    @Test
    @DisplayName("Deve retornar campos opcionais vazios como nulos")
    void deveRetornarCamposOpcionaisVaziosComoNulos() {
        EnderecoRequest pedido = new EnderecoRequest("Rua das Flores", "", null, " ", "", "", null);
        Mockito.when(enderecoRepository.save(Mockito.any(Endereco.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        EnderecoResponse resposta = enderecoService.cadastrar(pedido);

        Assertions.assertEquals("Rua das Flores", resposta.rua());
        Assertions.assertEquals(null, resposta.bairro());
        Assertions.assertEquals(null, resposta.cidade());
        Assertions.assertEquals(null, resposta.numero());
        Assertions.assertEquals(null, resposta.uf());
        Assertions.assertEquals(null, resposta.cep());
        Assertions.assertEquals(null, resposta.complemento());
    }
}
