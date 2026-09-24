package br.edu.scanner.analysis;

/**
 * Contrato de callback para notificar a Activity quando um código de barras válido é detectado.
 * Isola a ScanActivity da implementação concreta do ML Kit.
 */
public interface BarcodeListener {

    /**
     * Chamado quando um código de barras é detectado e validado com sucesso.
     *
     * @param rawValue O valor bruto do código detectado (ex: "7891234567890").
     * @param format   O formato do código (ex: Barcode.FORMAT_EAN_13).
     */
    void onBarcodeDetected(String rawValue, int format);
}
