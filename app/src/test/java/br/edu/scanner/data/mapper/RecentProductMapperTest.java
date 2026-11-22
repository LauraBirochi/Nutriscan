package br.edu.scanner.data.mapper;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

import br.edu.scanner.data.local.entity.RecentProductEntity;
import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.Produto;
import br.edu.scanner.model.TipoAlerta;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RecentProductMapperTest {

    @Test
    public void testToEntityAndBackToDomain() {
        Nutrientes nutrientes = new Nutrientes(120.0, 10.0, 8.0, 3.0, 1.5, 200.0, 2.0, 1.0);
        List<Alerta> alertas = Collections.singletonList(
                new Alerta(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, "Alto em Açúcar Adicionado")
        );

        Produto produto = new Produto(
                "7891000100103",
                "Biscoito Teste",
                "Marca Teste",
                "http://example.com/front.jpg",
                "http://example.com/nutrition.jpg",
                "Biscoitos",
                "d",
                "4",
                false,
                nutrientes,
                alertas
        );
        produto.setScannedAt(1700000000000L);

        RecentProductEntity entity = RecentProductMapper.toEntity(produto);
        assertNotNull(entity);
        assertEquals("7891000100103", entity.getEan());
        assertEquals("Biscoito Teste", entity.getNome());
        assertEquals("Marca Teste", entity.getMarca());
        assertEquals("http://example.com/front.jpg", entity.getImageUrl());
        assertEquals("http://example.com/nutrition.jpg", entity.getImageNutritionUrl());
        assertEquals(1700000000000L, entity.getScannedAt());
        assertFalse(entity.isAuditadoViaRotuloOficial());

        Produto domainRestored = RecentProductMapper.toDomain(entity);
        assertNotNull(domainRestored);
        assertEquals("7891000100103", domainRestored.getEan());
        assertEquals("Biscoito Teste", domainRestored.getNome());
        assertEquals("Marca Teste", domainRestored.getMarca());
        assertEquals("http://example.com/front.jpg", domainRestored.getImageUrl());
        assertEquals("http://example.com/nutrition.jpg", domainRestored.getImageNutritionUrl());
        assertEquals(1700000000000L, domainRestored.getScannedAt());
        assertEquals(1, domainRestored.getAlertas().size());
        assertEquals(120.0, domainRestored.getNutrientes().getValorEnergeticoKcal(), 0.001);
        assertNull(domainRestored.getIngredientes());
        assertFalse(domainRestored.hasIngredientes());

        // Teste com ingredientes informados
        Produto produtoComIngredientes = new Produto(
                "7891000100103",
                "Biscoito Teste",
                "Marca Teste",
                "http://example.com/front.jpg",
                "http://example.com/nutrition.jpg",
                "Biscoitos",
                "d",
                "4",
                false,
                nutrientes,
                alertas,
                "Farinha de trigo, açúcar, cacau"
        );
        RecentProductEntity entityComIngr = RecentProductMapper.toEntity(produtoComIngredientes);
        assertEquals("Farinha de trigo, açúcar, cacau", entityComIngr.getIngredientes());
        Produto restored = RecentProductMapper.toDomain(entityComIngr);
        assertEquals("Farinha de trigo, açúcar, cacau", restored.getIngredientes());
        assertTrue(restored.hasIngredientes());
    }

    @Test
    public void testNullSafety() {
        assertNull(RecentProductMapper.toEntity(null));
        assertNull(RecentProductMapper.toDomain(null));
        assertEquals(Collections.emptyList(), RecentProductMapper.toDomainList(null));
        assertEquals(Collections.emptyList(), RecentProductMapper.toDomainList(Collections.emptyList()));
    }
}

