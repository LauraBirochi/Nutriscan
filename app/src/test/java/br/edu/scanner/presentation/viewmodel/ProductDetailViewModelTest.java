package br.edu.scanner.presentation.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.Collections;
import java.util.List;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.model.TipoAlerta;
import br.edu.scanner.presentation.viewmodel.ProductDetailViewModel.AnvisaCardState;

public class ProductDetailViewModelTest {

    private ProductDetailViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new ProductDetailViewModel();
    }

    @Test
    public void resolveAnvisaCardStateCoversAllRegulatoryStates() {
        assertEquals(AnvisaCardState.SEM_DADOS_NUTRICIONAIS,
                ProductDetailViewModel.resolveAnvisaCardState(null));

        Produto semDados = buildProduto("7890001", "1", false,
                new Nutrientes(0, 0, 0, 0, 0, 0, 0, 0, false),
                Collections.emptyList());
        assertEquals(AnvisaCardState.SEM_DADOS_NUTRICIONAIS,
                ProductDetailViewModel.resolveAnvisaCardState(semDados));

        Produto comAlertas = buildProduto("7890002", "4", false,
                new Nutrientes(350, 20, 20, 5, 2, 100, 4, 1),
                Collections.singletonList(new Alerta(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, "Alto")));
        assertEquals(AnvisaCardState.COM_ALERTAS,
                ProductDetailViewModel.resolveAnvisaCardState(comAlertas));

        Produto incompleto = buildProduto("7890003", "3", false,
                new Nutrientes(150, 0, 0, 2, 1, 50, 3, 1, true, false, true, true),
                Collections.emptyList());
        assertEquals(AnvisaCardState.TABELA_INCOMPLETA,
                ProductDetailViewModel.resolveAnvisaCardState(incompleto));

        Produto nova4SemLupas = buildProduto("7890004", "4", true,
                new Nutrientes(2, 0, 0, 0, 0, 15, 0, 0),
                Collections.emptyList());
        assertEquals(AnvisaCardState.NOVA4_SEM_LUPAS,
                ProductDetailViewModel.resolveAnvisaCardState(nova4SemLupas));

        Produto saudavel = buildProduto("7890005", "1", false,
                new Nutrientes(90, 2, 0, 1, 0.5, 40, 5, 3),
                Collections.emptyList());
        assertEquals(AnvisaCardState.SAUDAVEL,
                ProductDetailViewModel.resolveAnvisaCardState(saudavel));
    }

    @Test
    public void hasValidNutrientsChecksFlagAndFallbackPositiveValues() {
        assertFalse(ProductDetailViewModel.hasValidNutrients(null));
        assertFalse(ProductDetailViewModel.hasValidNutrients(
                new Nutrientes(0, 0, 0, 0, 0, 0, 0, 0, false)));
        assertTrue(ProductDetailViewModel.hasValidNutrients(
                new Nutrientes(0, 0, 0, 0, 0, 0, 0, 0, true)));
        assertTrue(ProductDetailViewModel.hasValidNutrients(
                new Nutrientes(120, 0, 0, 0, 0, 0, 0, 0, false)));
    }

    @Test
    public void setInitialProductSetsOnlyOnce() {
        Produto first = buildProduto("7890001", "1", false,
                new Nutrientes(80, 1, 0, 1, 0, 10, 2, 1), Collections.emptyList());
        Produto second = buildProduto("7890002", "4", false,
                new Nutrientes(200, 10, 10, 5, 2, 100, 2, 1), Collections.emptyList());

        viewModel.setInitialProduct(first);
        viewModel.setInitialProduct(second);

        assertSame(first, viewModel.getProdutoLiveData().getValue());
    }

    @Test
    public void buildShareTextHandlesCompleteAndNullCases() {
        assertEquals("", ProductDetailViewModel.buildShareText(null));
        Produto produto = buildProduto("7891000100103", "3", false,
                new Nutrientes(200, 10, 5, 4, 2, 100, 3, 1),
                Collections.singletonList(new Alerta(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, "Alto")));
        String shareText = ProductDetailViewModel.buildShareText(produto);
        assertTrue(shareText.contains("Produto Teste (Marca Teste)"));
        assertTrue(shareText.contains("Alertas ANVISA: 1"));
        assertTrue(shareText.contains("7891000100103"));
    }

    private static Produto buildProduto(
            String ean,
            String novaGroup,
            boolean liquido,
            Nutrientes nutrientes,
            List<Alerta> alertas
    ) {
        return new Produto(
                ean,
                "Produto Teste",
                "Marca Teste",
                null,
                "Categoria",
                "c",
                novaGroup,
                liquido,
                nutrientes,
                alertas
        );
    }
}
