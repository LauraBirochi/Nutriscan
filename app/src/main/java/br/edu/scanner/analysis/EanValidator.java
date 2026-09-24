package br.edu.scanner.analysis;

/**
 * Validador matemático de integridade para códigos de barras EAN-13 e EAN-8.
 *
 * Aplica o algoritmo de verificação de dígito módulo 10 (Luhn adaptado para EAN)
 * conforme a especificação GS1 internacional.
 */
public final class EanValidator {

    private EanValidator() {
        // Utilitário estático — não deve ser instanciado.
    }

    /**
     * Valida se um código EAN-13 possui dígito verificador correto.
     *
     * @param rawValue O código de barras bruto como string numérica de 13 dígitos.
     * @return true se o código for um EAN-13 válido, false caso contrário.
     */
    public static boolean isValidEan13(String rawValue) {
        if (rawValue == null || rawValue.length() != 13) return false;
        return hasValidCheckDigit(rawValue, 13);
    }

    /**
     * Valida se um código EAN-8 possui dígito verificador correto.
     *
     * @param rawValue O código de barras bruto como string numérica de 8 dígitos.
     * @return true se o código for um EAN-8 válido, false caso contrário.
     */
    public static boolean isValidEan8(String rawValue) {
        if (rawValue == null || rawValue.length() != 8) return false;
        return hasValidCheckDigit(rawValue, 8);
    }

    /**
     * Verifica se a string é composta exclusivamente por dígitos numéricos.
     *
     * @param rawValue O valor a verificar.
     * @return true se o valor for totalmente numérico.
     */
    public static boolean isNumeric(String rawValue) {
        if (rawValue == null || rawValue.isEmpty()) return false;
        for (char c : rawValue.toCharArray()) {
            if (!Character.isDigit(c)) return false;
        }
        return true;
    }

    /**
     * Algoritmo de dígito verificador módulo 10 (GS1 EAN).
     * Pesos: posições ímpares (a partir da esquerda, 1-indexado) recebem peso 1,
     * posições pares recebem peso 3. A soma dos produtos deve ser divisível por 10.
     *
     * @param code   Código completo incluindo o dígito verificador na última posição.
     * @param length Comprimento esperado (8 para EAN-8, 13 para EAN-13).
     * @return true se o dígito verificador for matematicamente correto.
     */
    private static boolean hasValidCheckDigit(String code, int length) {
        if (!isNumeric(code)) return false;

        int sum = 0;
        for (int i = 0; i < length - 1; i++) {
            int digit = code.charAt(i) - '0';
            // Posições pares (0-indexado, i.e. i=1,3,5,...) recebem peso 3
            int weight = (i % 2 == 0) ? 1 : 3;
            sum += digit * weight;
        }

        int computedCheck = (10 - (sum % 10)) % 10;
        int actualCheck = code.charAt(length - 1) - '0';
        return computedCheck == actualCheck;
    }
}
