# 🥗 Catálogo de Skills & Governança — NutriScan (Android Scanner)

Este diretório contém as **skills locais do workspace** (`.agents/skills/`), calibradas especificamente para o aplicativo Android nativo **NutriScan** (`br.edu.scanner`). O projeto combina visão computacional com **CameraX e Google ML Kit** (leitura de código de barras e OCR de tabelas nutricionais), consumo resiliente da API do Open Food Facts e cálculo dos selos de rotulagem nutricional frontal da **ANVISA (RDC 429/2020 e IN 75/2020)**.

---

## 📷 1. Família: Visão Computacional & Interface Mobile (Core)
O coração da experiência interativa de escaneamento em tempo real:

- [camerax](camerax/SKILL.md): **Core de Visão Computacional**. Procedimentos e boas práticas oficiais do Google para Android CameraX, ciclo de vida do `ImageAnalysis` e `ImageCapture`, integração com ML Kit e padrão mandatório de encadeamento/reatribuição fluente de builders.
- [mobile-app-ui-design](mobile-app-ui-design/SKILL.md): **Core de Design Mobile**. Regras ergonômicas para Android (grid de 8 pontos, regra de cores 60/30/10, posicionamento de ações na *thumb zone*, hierarquia visual e estados de carregamento/vazio).

---

## ⚙️ 2. Família: Resiliência, Premissas & Qualidade
Garante que o pipeline de frames e a integração com APIs públicas não causem travamentos ou falhas silenciosas:

- [assumptions](assumptions/SKILL.md): **Auditoria de Premissas e Casos de Borda**. Mapeia condições críticas implícitas:
  - Fechamento obrigatório de `imageProxy.close()` em todos os fluxos (evitando congelamento da câmera);
  - Normalização de códigos UPC-A (12 dígitos) vs EAN-13 (13 dígitos com padding `0`) no Open Food Facts;
  - Tratamento de campos nulos em requisições multilíngues (`product_name_en`);
  - Verificação em tempo de execução da permissão de câmera (`CAMERA`).
- [code-review](code-review/SKILL.md): Revisão estática de código Java, adesão à Clean Architecture (`domain`, `data`, `presentation`, `analysis`), prevenção de vazamentos de memória (listeners e contexts) e tratamento nulo defensivo.
- [performance-profiler](performance-profiler/SKILL.md): Análise de processamento de frames em tempo real (evitando processamento pesado na *Main Thread*), concorrência no `ExecutorService` e eficiência do Cache L1 (`LruCache`).
- [test-fixing](test-fixing/SKILL.md): Diagnóstico e resolução de falhas na suíte de testes unitários (`.\gradlew.bat testDebugUnitTest`), garantindo a integridade dos cálculos da ANVISA (`ClassificacaoAnvisa`) e validações de código (`EanValidator`).

---

## 🏛️ 3. Família: Arquitetura, Navegação & Roadmap
Organização estrutural e expansão do aplicativo:

- [architect-review](architect-review/SKILL.md): Revisão macro das camadas da Clean Architecture, independência da camada `domain` em relação ao Android SDK e padrão Repository.
- [repo-map](repo-map/SKILL.md): Navegação estruturada e econômica pelos pacotes Java e layouts XML, reduzindo o custo de tokens dos modelos.
- [ideate](ideate/SKILL.md): Brainstorming e refinamento de novos recursos de produto (histórico de escaneamentos, modo offline com Room, favoritos e compartilhamento).

---

## 🚫 4. Políticas de Bloqueio Global (`.agents/plugins.json`)

Para evitar degradação de performance por sobrecarga de contexto e impedir alucinações com ferramentas web, o arquivo `.agents/plugins.json` define a seguinte política de herança:

```json
{
  "inherits": [
    {
      "path": "~/.gemini/config/plugins.json",
      "exclude": ["claude-bughunter"]
    }
  ],
  "entries": []
}
```

### Justificativa dos Bloqueios:
1. **`claude-bughunter` (Bloqueado):**
   - Contém mais de 40 skills de exploração ofensiva web (`hunt-xss`, `hunt-sqli`, `hunt-rce`, `hunt-k8s`, etc.).
   - **Motivo:** O NutriScan é um aplicativo móvel de consumo e saúde, não um alvo de pentest web. Carregar dezenas de skills ofensivas degrada a latência e distrai o assistente de tarefas de desenvolvimento Android.
2. **`android-cli-plugin` (Mantido Ativo):**
   - **Motivo:** Como o NutriScan é um projeto Android nativo, o plugin fornece suporte a comandos do Android SDK, emuladores e adb, sendo 100% pertinente para este workspace.
