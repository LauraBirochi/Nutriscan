package br.edu.scanner;

import org.junit.Test;

import java.util.List;

import br.edu.scanner.domain.ClassificacaoAnvisa;
import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.TipoAlerta;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Testes unitários para o serviço {@link ClassificacaoAnvisa}.
 *
 * Cobertura de regras da RDC 429/2020 e IN 75/2020:
 *  - Alimentos sólidos com açúcares, gorduras ou sódio acima/abaixo do limiar.
 *  - Alimentos líquidos com limiares específicos (metade do valor do sólido).
 *  - Limiares exatos de fronteira (boundary conditions).
 *  - Produtos com múltiplos alertas simultâneos (ex: ultraprocessados).
 *  - Entradas nulas e zeradas (resiliência).
 */
public class ClassificacaoAnvisaTest {

    // -----------------------------------------------------------------------
    // Sólidos (base 100g)
    // Limites: Açúcar >= 15g, Gordura Sat >= 6g, Sódio >= 600mg
    // -----------------------------------------------------------------------

    @Test
    public void solido_abaixoDeTodosOsLimites_semAlertas() {
        Nutrientes nut = new Nutrientes(200, 10, 5.0, 5, 2.0, 150, 8, 4);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, false);

        assertTrue(alertas.isEmpty());
    }

    @Test
    public void solido_altoEmAcucar_retornaAlertaAcucar() {
        Nutrientes nut = new Nutrientes(350, 25, 18.0, 4, 1.5, 100, 2, 0);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, false);

        assertEquals(1, alertas.size());
        assertEquals(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, alertas.get(0).getTipo());
    }

    @Test
    public void solido_altoEmGorduraSaturada_retornaAlertaGordura() {
        Nutrientes nut = new Nutrientes(450, 5, 2.0, 20, 8.5, 200, 5, 1);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, false);

        assertEquals(1, alertas.size());
        assertEquals(TipoAlerta.ALTO_EM_GORDURA_SATURADA, alertas.get(0).getTipo());
    }

    @Test
    public void solido_altoEmSodio_retornaAlertaSodio() {
        // Ex: Salgadinho de milho com 800mg sódio por 100g
        Nutrientes nut = new Nutrientes(500, 2, 0.0, 25, 4.0, 800, 6, 2);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, false);

        assertEquals(1, alertas.size());
        assertEquals(TipoAlerta.ALTO_EM_SODIO, alertas.get(0).getTipo());
    }

    @Test
    public void solido_limiarExato_geraAlertas() {
        // Exatamente no limite deve gerar o alerta (>= limite)
        Nutrientes nut = new Nutrientes(300, 15, 15.0, 10, 6.0, 600, 5, 2);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, false);

        assertEquals(3, alertas.size());
    }

    @Test
    public void solido_ultraprocessado_tresAlertasSimultaneos() {
        // Ex: Biscoito recheado muito doce, gorduroso e com alto sódio
        Nutrientes nut = new Nutrientes(480, 40, 30.0, 22, 11.0, 650, 4, 1);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, false);

        assertEquals(3, alertas.size());
    }

    // -----------------------------------------------------------------------
    // Líquidos (base 100ml)
    // Limites: Açúcar >= 7.5g, Gordura Sat >= 3g, Sódio >= 300mg
    // -----------------------------------------------------------------------

    @Test
    public void liquido_refrigerante_altoEmAcucar() {
        // Refrigerante padrão: ~10.6g açúcar por 100ml (limite é 7.5g)
        Nutrientes nut = new Nutrientes(42, 10.6, 10.6, 0, 0, 10, 0, 0);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, true);

        assertEquals(1, alertas.size());
        assertEquals(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, alertas.get(0).getTipo());
    }

    @Test
    public void liquido_sucoIntegralSemAcucarAdicionado_semAlerta() {
        // Suco integral: tem açúcares totais da fruta, mas 0 açúcares adicionados
        Nutrientes nut = new Nutrientes(45, 11.0, 0.0, 0, 0, 5, 0.5, 0.5);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, true);

        assertTrue(alertas.isEmpty());
    }

    @Test
    public void liquido_bebidaLacteaGordurosa_altoEmGordura() {
        Nutrientes nut = new Nutrientes(120, 5, 3.0, 6, 4.0, 80, 3, 0);
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(nut, true);

        assertEquals(1, alertas.size());
        assertEquals(TipoAlerta.ALTO_EM_GORDURA_SATURADA, alertas.get(0).getTipo());
    }

    // -----------------------------------------------------------------------
    // Resiliência / Casos Nulos
    // -----------------------------------------------------------------------

    @Test
    public void nutrientesNulo_retornaListaVazia() {
        List<Alerta> alertas = ClassificacaoAnvisa.classificar(null, false);
        assertTrue(alertas.isEmpty());
    }
}
