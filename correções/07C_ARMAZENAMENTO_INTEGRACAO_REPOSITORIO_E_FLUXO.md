# 🔗 Módulo 07C — Integração do Armazenamento com o Fluxo de Escaneamento, OCR e Offline

**Projeto:** NutriScan (`br.edu.scanner`)  
**Arquivos Alvo:**
- `app/src/main/java/br/edu/scanner/ScanActivity.java`
- `app/src/main/java/br/edu/scanner/ProductDetailActivity.java`
- `app/src/main/java/br/edu/scanner/SettingsActivity.java`  
**Dependências:** `07A_ARMAZENAMENTO_SCHEMA_E_ENTIDADES.md` e `07B_ARMAZENAMENTO_DAO_E_MOTOR_DE_EVICCAO_30.md`  
**Status:** Pronto para implementação

---

## 🎯 1. Objetivo deste Módulo

Conectar o motor de armazenamento (`HistoryStorageManager`) aos pontos exatos do ciclo de vida do aplicativo já existentes, garantindo:
1. **Gravação Automática no Escaneamento (`ScanActivity`):** Todo produto lido pela câmera e retornado com sucesso é inserido no topo dos 30 mais recentes.
2. **Consulta Offline Real (`ScanActivity`):** Se o celular estiver sem internet, antes de exibir erro de rede, verifica se o código escaneado está entre os 30 produtos salvos localmente.
3. **Sincronização Pós-OCR (`ProductDetailActivity`):** Quando o usuário escaneia a tabela nutricional via câmera OCR, o registro salvo nos 30 mais recentes é atualizado com os novos nutrientes e lupas da ANVISA.
4. **Controle de Preferências (`SettingsActivity`):** Integração com o `switchHistory` já existente na tela de Configurações.

---

## 💻 2. Pontos Exatos de Implementação

### 2.1. Integração em `ScanActivity.java` (Gravação + Fallback Offline)

**Arquivo:** `app/src/main/java/br/edu/scanner/ScanActivity.java`  
**Linhas afetadas:** 199–230

#### Problema Atual na Linha 199:
Atualmente, `ScanActivity` verifica `if (!NetworkHelper.isNetworkAvailable(ScanActivity.this))` e **aborta imediatamente** antes mesmo de checar o cache local. Se o usuário estiver sem internet no supermercado e escanear um dos 30 produtos já consultados, o app bloqueia a leitura.

#### Código Antes (Linhas 199–229):
```java
            if (!br.edu.scanner.data.NetworkHelper.isNetworkAvailable(ScanActivity.this)) {
                setScanningUiState(false);
                isLoading = false;
                Toast.makeText(ScanActivity.this,
                        "Sem conexão com a internet. Verifique o Wi-Fi ou Dados Móveis do aparelho.",
                        Toast.LENGTH_LONG).show();

                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    if (barcodeAnalyzer != null && !isFinishing() && !isDestroyed()) {
                        barcodeAnalyzer.resume();
                    }
                }, 3000);
                return;
            }

            productRepository.getProductByBarcode(rawValue, new ProductCallback() {
                @Override
                public void onSuccess(Produto produto) {
                    runOnUiThread(() -> {
                        setScanningUiState(false);
                        isLoading = false;
                        if (isFinishing() || isDestroyed()) return;

                        Log.d(TAG, "Produto obtido: " + produto.getNome() +
                                " | Marca: " + produto.getMarca() +
                                " | Alertas ANVISA: " + produto.getAlertas().size());

                        Intent intent = ProductDetailActivity.newIntent(ScanActivity.this, produto);
                        startActivity(intent);
                    });
                }
```

#### Código Depois (Com Gravação nos 30 Recentes e Fallback Offline):
```java
            if (!br.edu.scanner.data.NetworkHelper.isNetworkAvailable(ScanActivity.this)) {
                // Tenta recuperar dos 30 produtos mais recentes salvos localmente antes de falhar
                br.edu.scanner.data.local.HistoryStorageManager.getInstance(ScanActivity.this)
                        .findCachedProductByEan(rawValue, cachedProduto -> {
                            if (isFinishing() || isDestroyed()) return;

                            if (cachedProduto != null) {
                                setScanningUiState(false);
                                isLoading = false;
                                // Atualiza o timestamp para mover o produto para o topo (#1 dos 30)
                                br.edu.scanner.data.local.HistoryStorageManager.getInstance(ScanActivity.this)
                                        .recordScannedProduct(cachedProduto);

                                Toast.makeText(ScanActivity.this,
                                        "Modo offline: exibindo produto salvo no histórico recente.",
                                        Toast.LENGTH_SHORT).show();

                                Intent intent = ProductDetailActivity.newIntent(ScanActivity.this, cachedProduto);
                                startActivity(intent);
                            } else {
                                setScanningUiState(false);
                                isLoading = false;
                                Toast.makeText(ScanActivity.this,
                                        "Sem conexão com a internet. Verifique o Wi-Fi ou Dados Móveis do aparelho.",
                                        Toast.LENGTH_LONG).show();

                                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                                    if (barcodeAnalyzer != null && !isFinishing() && !isDestroyed()) {
                                        barcodeAnalyzer.resume();
                                    }
                                }, 3000);
                            }
                        });
                return;
            }

            productRepository.getProductByBarcode(rawValue, new ProductCallback() {
                @Override
                public void onSuccess(Produto produto) {
                    runOnUiThread(() -> {
                        setScanningUiState(false);
                        isLoading = false;
                        if (isFinishing() || isDestroyed()) return;

                        Log.d(TAG, "Produto obtido: " + produto.getNome() +
                                " | Marca: " + produto.getMarca() +
                                " | Alertas ANVISA: " + produto.getAlertas().size());

                        // Regra dos 30 Mais Recentes: Salva/atualiza no topo do histórico local
                        br.edu.scanner.data.local.HistoryStorageManager.getInstance(ScanActivity.this)
                                .recordScannedProduct(produto);

                        Intent intent = ProductDetailActivity.newIntent(ScanActivity.this, produto);
                        startActivity(intent);
                    });
                }
```

---

### 2.2. Integração em `ProductDetailActivity.java` (Atualização Pós-OCR)

**Arquivo:** `app/src/main/java/br/edu/scanner/ProductDetailActivity.java`  
**Linhas afetadas:** 95–106

Quando o usuário fotografa a tabela nutricional via `OcrScanActivity`, o objeto `produto` em memória recebe `produto.updateNutrientes(ocrNut, novosAlertas)`. Precisamos persistir essa atualização no registro correspondente dentro dos 30 itens do banco para que, ao abrir o histórico depois, a tabela já apareça preenchida.

#### Código Antes (Linhas 95–106):
```java
    private final ActivityResultLauncher<Intent> ocrScanLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Nutrientes ocrNut = (Nutrientes) result.getData().getSerializableExtra(OcrScanActivity.EXTRA_NUTRIENTES_RESULT);
                    if (ocrNut != null && produto != null) {
                        List<Alerta> novosAlertas = br.edu.scanner.domain.ClassificacaoAnvisa.classificar(ocrNut, produto.isLiquido());
                        produto.updateNutrientes(ocrNut, novosAlertas);
                        loadProductData();
                        Toast.makeText(this, "Tabela nutricional atualizada e classificada com sucesso!", Toast.LENGTH_LONG).show();
                    }
                }
            });
```

#### Código Depois:
```java
    private final ActivityResultLauncher<Intent> ocrScanLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Nutrientes ocrNut = (Nutrientes) result.getData().getSerializableExtra(OcrScanActivity.EXTRA_NUTRIENTES_RESULT);
                    if (ocrNut != null && produto != null) {
                        List<Alerta> novosAlertas = br.edu.scanner.domain.ClassificacaoAnvisa.classificar(ocrNut, produto.isLiquido());
                        produto.updateNutrientes(ocrNut, novosAlertas);

                        // Persiste a tabela nutricional lida por OCR no banco local (Top 30)
                        br.edu.scanner.data.local.HistoryStorageManager.getInstance(this)
                                .recordScannedProduct(produto);

                        loadProductData();
                        Toast.makeText(this, "Tabela nutricional atualizada e classificada com sucesso!", Toast.LENGTH_LONG).show();
                    }
                }
            });
```

---

### 2.3. Integração Opcional em `SettingsActivity.java` (Comportamento ao Desativar Histórico)

**Arquivo:** `app/src/main/java/br/edu/scanner/SettingsActivity.java`  
**Linhas afetadas:** 140–145

Atualmente, o switch de histórico já salva a flag booleana em `PreferencesHelper`:
```java
        if (switchHistory != null) {
            switchHistory.setChecked(PreferencesHelper.isHistoryEnabled(this));
            switchHistory.setOnCheckedChangeListener((buttonView, isChecked) -> {
                PreferencesHelper.setHistoryEnabled(this, isChecked);
                // [ESPAÇO ABERTO - DECISÃO DE UI NAS CONFIGURAÇÕES]:
                // Caso deseje que ao desligar o switch o histórico existente seja apagado,
                // ou exibir um botão "Limpar Histórico Agora" na tela de Configurações,
                // descomente a chamada abaixo:
                //
                // if (!isChecked) {
                //     br.edu.scanner.data.local.HistoryStorageManager.getInstance(this).clearAllHistory(null);
                // }
            });
        }
```

---

## ✅ 3. Critérios de Aceite deste Módulo

- [ ] Escanear um produto com internet salva-o imediatamente no banco local (se `isHistoryEnabled == true`).
- [ ] Escanear um produto sem internet consulta primeiro o banco local dos 30 recentes; se existir, abre a `ProductDetailActivity` normalmente.
- [ ] Atualizar nutrientes via OCR persiste os novos valores e alertas no registro do histórico.
