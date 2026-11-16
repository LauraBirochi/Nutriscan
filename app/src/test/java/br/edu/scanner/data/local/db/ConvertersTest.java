package br.edu.scanner.data.local.db;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;
import br.edu.scanner.model.TipoAlerta;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class ConvertersTest {

    @Test
    public void testNutrientesSerializationAndDeserialization() {
        Nutrientes nutrientes = new Nutrientes(250.0, 18.5, 12.0, 8.0, 5.5, 350.0, 4.0, 2.5);
        String json = Converters.fromNutrientes(nutrientes);
        assertNotNull(json);

        Nutrientes restored = Converters.toNutrientes(json);
        assertNotNull(restored);
        assertEquals(250.0, restored.getValorEnergeticoKcal(), 0.001);
        assertEquals(18.5, restored.getAcucaresTotaisG(), 0.001);
        assertEquals(12.0, restored.getAcucaresAdicionadosG(), 0.001);
        assertEquals(5.5, restored.getGordurasSaturadasG(), 0.001);
        assertEquals(350.0, restored.getSodioMg(), 0.001);
    }

    @Test
    public void testNutrientesNullSafety() {
        assertNull(Converters.fromNutrientes(null));
        assertNull(Converters.toNutrientes(null));
        assertNull(Converters.toNutrientes(""));
    }

    @Test
    public void testAlertasSerializationAndDeserialization() {
        List<Alerta> alertas = new ArrayList<>();
        alertas.add(new Alerta(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, "Alto em Açúcar Adicionado"));
        alertas.add(new Alerta(TipoAlerta.ALTO_EM_SODIO, "Alto em Sódio"));

        String json = Converters.fromAlertasList(alertas);
        assertNotNull(json);

        List<Alerta> restored = Converters.toAlertasList(json);
        assertNotNull(restored);
        assertEquals(2, restored.size());
        assertEquals(TipoAlerta.ALTO_EM_ACUCAR_ADICIONADO, restored.get(0).getTipo());
        assertEquals(TipoAlerta.ALTO_EM_SODIO, restored.get(1).getTipo());
    }

    @Test
    public void testAlertasNullSafety() {
        assertNull(Converters.fromAlertasList(null));
        assertEquals(Collections.emptyList(), Converters.toAlertasList(null));
        assertEquals(Collections.emptyList(), Converters.toAlertasList(""));
    }
}

