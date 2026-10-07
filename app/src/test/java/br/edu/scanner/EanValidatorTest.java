package br.edu.scanner;

import org.junit.Test;

import br.edu.scanner.analysis.EanValidator;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Testes unitários para {@link EanValidator}.
 *
 * Cobertura matemática seguindo a skill test-fixing:
 *  - Valores dentro do domínio (EAN-13 e EAN-8 válidos reais).
 *  - Dígitos verificadores corrompidos (must fail).
 *  - Entradas inválidas: nula, vazia, tamanho errado, caracteres não numéricos.
 *  - Códigos brasileiros (prefixo 789/790) e internacionais.
 */
public class EanValidatorTest {

    // -----------------------------------------------------------------------
    // EAN-13 — Casos válidos
    // -----------------------------------------------------------------------

    @Test
    public void ean13_codigoBrasileiroValido_retornaTrue() {
        // Coca-Cola 350ml Brasil — código real com dígito verificador correto
        assertTrue(EanValidator.isValidEan13("7891000315507"));
    }

    @Test
    public void ean13_codigoInternacionalValido_retornaTrue() {
        // Oreo original — código de referência GS1
        assertTrue(EanValidator.isValidEan13("7622210449283"));
    }

    @Test
    public void ean13_digitoVerificadorErrado_retornaFalse() {
        // Último dígito alterado de 7 → 9
        assertFalse(EanValidator.isValidEan13("7891000315509"));
    }

    @Test
    public void ean13_tamanhoErrado_12digitos_retornaFalse() {
        assertFalse(EanValidator.isValidEan13("789100031550"));
    }

    @Test
    public void ean13_tamanhoErrado_14digitos_retornaFalse() {
        assertFalse(EanValidator.isValidEan13("78910003155070"));
    }

    @Test
    public void ean13_nulo_retornaFalse() {
        assertFalse(EanValidator.isValidEan13(null));
    }

    @Test
    public void ean13_vazio_retornaFalse() {
        assertFalse(EanValidator.isValidEan13(""));
    }

    @Test
    public void ean13_comLetras_retornaFalse() {
        assertFalse(EanValidator.isValidEan13("78910003A5507"));
    }

    // -----------------------------------------------------------------------
    // UPC-A (12 dígitos) — Casos válidos e inválidos
    // -----------------------------------------------------------------------

    @Test
    public void upcA_codigoValidoMonsterStrawberry_retornaTrue() {
        // Monster Ultra Strawberry Dreams 16oz UPC
        assertTrue(EanValidator.isValidUpcA("070847891857"));
    }

    @Test
    public void upcA_codigoValidoPadrao_retornaTrue() {
        // UPC-A de referência GS1 padrão
        assertTrue(EanValidator.isValidUpcA("012345678905"));
    }

    @Test
    public void upcA_digitoVerificadorErrado_retornaFalse() {
        assertFalse(EanValidator.isValidUpcA("070847891859"));
    }

    @Test
    public void upcA_tamanhoErrado_11digitos_retornaFalse() {
        assertFalse(EanValidator.isValidUpcA("07084789185"));
    }

    @Test
    public void upcA_nulo_retornaFalse() {
        assertFalse(EanValidator.isValidUpcA(null));
    }

    // -----------------------------------------------------------------------
    // EAN-8 — Casos válidos
    // -----------------------------------------------------------------------

    @Test
    public void ean8_codigoValido_retornaTrue() {
        // EAN-8 de referência padrão GS1
        assertTrue(EanValidator.isValidEan8("96385074"));
    }

    @Test
    public void ean8_digitoVerificadorErrado_retornaFalse() {
        assertFalse(EanValidator.isValidEan8("96385075"));
    }

    @Test
    public void ean8_tamanhoErrado_7digitos_retornaFalse() {
        assertFalse(EanValidator.isValidEan8("9638507"));
    }

    @Test
    public void ean8_nulo_retornaFalse() {
        assertFalse(EanValidator.isValidEan8(null));
    }

    @Test
    public void ean8_vazio_retornaFalse() {
        assertFalse(EanValidator.isValidEan8(""));
    }

    // -----------------------------------------------------------------------
    // isNumeric — Casos de borda
    // -----------------------------------------------------------------------

    @Test
    public void isNumeric_apenasDigitos_retornaTrue() {
        assertTrue(EanValidator.isNumeric("123456"));
    }

    @Test
    public void isNumeric_comEspaco_retornaFalse() {
        assertFalse(EanValidator.isNumeric("123 456"));
    }

    @Test
    public void isNumeric_comHifen_retornaFalse() {
        assertFalse(EanValidator.isNumeric("123-456"));
    }

    @Test
    public void isNumeric_nulo_retornaFalse() {
        assertFalse(EanValidator.isNumeric(null));
    }

    @Test
    public void isNumeric_vazio_retornaFalse() {
        assertFalse(EanValidator.isNumeric(""));
    }
}
