package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.endereco.EnderecoRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.familia.FamiliaComEnderecoRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.familia.FamiliaRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.familia.FamiliaResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Endereco;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.EnderecoNaoExisteException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.NotExistsByIdException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.EnderecoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FamiliaService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class FamiliaServiceTests {

    @Mock
    private FamiliaRepository familias;

    @Mock
    private EnderecoRepository enderecos;

    @InjectMocks
    private FamiliaService familiaService;

    @Nested
    @DisplayName("Listar famílias")
    class ListarTeste {

        @Test
        @DisplayName("Deve retornar lista vazia quando não houver famílias")
        void deveRetornarListaVazia() {
            Mockito.when(familias.findAll(Mockito.any(Sort.class))).thenReturn(List.of());

            List<FamiliaResponse> resposta = familiaService.listar();

            Assertions.assertTrue(resposta.isEmpty());
        }

        @Test
        @DisplayName("Deve listar a família com seu endereço")
        void deveListarFamiliaComEndereco() {
            Mockito.when(familias.findAll(Mockito.any(Sort.class))).thenReturn(List.of(familiaComEndereco()));

            List<FamiliaResponse> resposta = familiaService.listar();

            Assertions.assertEquals(1, resposta.size());
            Assertions.assertEquals(7, resposta.getFirst().id());
            Assertions.assertEquals("Takara", resposta.getFirst().nome());
            Assertions.assertEquals("Rua A", resposta.getFirst().endereco().rua());
        }
    }

    @Nested
    @DisplayName("Buscar família por ID")
    class BuscarPorIdTeste {

        @Test
        @DisplayName("Deve retornar a família encontrada e seu endereço")
        void deveRetornarFamiliaEncontrada() {
            Mockito.when(familias.findById(7)).thenReturn(Optional.of(familiaComEndereco()));

            FamiliaResponse resposta = familiaService.buscarPorId(7);

            Assertions.assertEquals(7, resposta.id());
            Assertions.assertEquals("Takara", resposta.nome());
            Assertions.assertEquals(8, resposta.endereco().id());
            Assertions.assertEquals("Rua A", resposta.endereco().rua());
        }

        @Test
        @DisplayName("Deve informar quando a família não for encontrada")
        void deveRejeitarFamiliaInexistente() {
            Mockito.when(familias.findById(99)).thenReturn(Optional.empty());

            Assertions.assertThrows(NotExistsByIdException.class, () -> familiaService.buscarPorId(99));
        }
    }

    @Nested
    @DisplayName("Cadastrar família com endereço existente")
    class CadastrarTeste {

        @Test
        @DisplayName("Deve vincular a família ao endereço cadastrado")
        void deveVincularEnderecoExistente() {
            Endereco endereco = new Endereco();
            endereco.setId(8);
            Mockito.when(enderecos.findById(8)).thenReturn(Optional.of(endereco));
            Mockito.when(familias.save(Mockito.any(Familia.class))).thenAnswer(invocacao -> {
                Familia familia = invocacao.getArgument(0);
                Assertions.assertEquals(endereco, familia.getEndereco());
                return familia;
            });

            FamiliaResponse resposta = familiaService.cadastrar(new FamiliaRequest("Takara", 8));

            Assertions.assertEquals(8, resposta.endereco().id());
            Mockito.verify(enderecos, Mockito.never()).save(Mockito.any());
        }

        @Test
        @DisplayName("Deve rejeitar o cadastro quando o endereço não existir")
        void deveRejeitarEnderecoInexistente() {
            Mockito.when(enderecos.findById(99)).thenReturn(Optional.empty());

            Assertions.assertThrows(EnderecoNaoExisteException.class,
                    () -> familiaService.cadastrar(new FamiliaRequest("Takara", 99)));

            Mockito.verify(familias, Mockito.never()).save(Mockito.any());
            Mockito.verify(enderecos, Mockito.never()).save(Mockito.any());
        }
    }

    @Nested
    @DisplayName("Cadastrar família e endereço juntos")
    class CadastrarComEnderecoTeste {

        @Test
        @DisplayName("Deve normalizar o cadastro e vincular o endereço salvo")
        void deveNormalizarCadastroEVincularEnderecoSalvo() {
            FamiliaComEnderecoRequest pedido = new FamiliaComEnderecoRequest(" Takara ",
                    new EnderecoRequest(" Rua A ", " Bairro ", " São Paulo ", " 10 ", "sp", "01504-001", " "));
            Mockito.when(enderecos.save(Mockito.any(Endereco.class))).thenAnswer(invocacao -> {
                Endereco endereco = invocacao.getArgument(0);
                endereco.setId(8);
                return endereco;
            });
            Mockito.when(familias.saveAndFlush(Mockito.any(Familia.class))).thenAnswer(invocacao -> {
                Familia familia = invocacao.getArgument(0);
                Assertions.assertEquals("Takara", familia.getNome());
                Assertions.assertEquals(8, familia.getEndereco().getId());
                familia.setId(7);
                return familia;
            });

            FamiliaResponse resposta = familiaService.cadastrarComEndereco(pedido);

            Assertions.assertEquals(7, resposta.id());
            Assertions.assertEquals("Takara", resposta.nome());
            Assertions.assertEquals(8, resposta.endereco().id());
            Assertions.assertEquals("Rua A", resposta.endereco().rua());
            Assertions.assertEquals("SP", resposta.endereco().uf());
            Assertions.assertEquals(null, resposta.endereco().complemento());
        }
    }

    private Familia familiaComEndereco() {
        Endereco endereco = new Endereco();
        endereco.setId(8);
        endereco.setRua("Rua A");

        Familia familia = new Familia();
        familia.setId(7);
        familia.setNome("Takara");
        familia.setEndereco(endereco);
        return familia;
    }
}
