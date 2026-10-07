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
        return hasValidCheckDigit(rawValue);
    }

    /**
     * Valida se um código UPC-A possui dígito verificador correto.
     *
     * @param rawValue O código de barras bruto como string numérica de 12 dígitos.
     * @return true se o código for um UPC-A válido, false caso contrário.
     */
    public static boolean isValidUpcA(String rawValue) {
        if (rawValue == null || rawValue.length() != 12) return false;
        return hasValidCheckDigit(rawValue);
    }

    /**
     * Valida se um código EAN-8 possui dígito verificador correto.
     *
     * @param rawValue O código de barras bruto como string numérica de 8 dígitos.
     * @return true se o código for um EAN-8 válido, false caso contrário.
     */
    public static boolean isValidEan8(String rawValue) {
        if (rawValue == null || rawValue.length() != 8) return false;
        return hasValidCheckDigit(rawValue);
    }

    /**
     * Verifica se a string é composta exclusivamente por dígitos numéricos.
     *
     * @param rawValue O valor a verificar.
     * @return true se o valor for totalmente numérico.
     */
    public static boolean isNumeric(String rawValue) {
        if (rawValue == null || rawValue.isEmpty()) return false;
        for (int i = 0; i < rawValue.length(); i++) {
            char c = rawValue.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /**
     * Algoritmo oficial GS1 de dígito verificador módulo 10.
     * Da direita para a esquerda (antes do dígito de checagem),
     * os dígitos alternam pesos 3 e 1.
     *
     * @param code Código completo incluindo o dígito verificador na última posição.
     * @return true se o dígito verificador for matematicamente correto.
     */
    private static boolean hasValidCheckDigit(String code) {
        if (!isNumeric(code) || code.length() < 2) return false;

        int sum = 0;
        int length = code.length();
        int multiplier = 3;

        for (int i = length - 2; i >= 0; i--) {
            int digit = code.charAt(i) - '0';
            sum += digit * multiplier;
            multiplier = (multiplier == 3) ? 1 : 3;
        }

        int computedCheck = (10 - (sum % 10)) % 10;
        int actualCheck = code.charAt(length - 1) - '0';
        return computedCheck == actualCheck;
    }
}
