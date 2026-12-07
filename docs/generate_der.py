# -*- coding: utf-8 -*-
"""
Script de geracao do Diagrama Entidade-Relacionamento (DER) do NutriScan.
Gera os formatos:
 - docs/diagrama_er.svg (vetorial puro)
 - docs/diagrama_er.puml (PlantUML acadêmico)
 - docs/diagrama_er.png (alta resolução 300 DPI para Overleaf/LaTeX)
"""

import os
import subprocess
from PIL import Image

def generate_svg():
    svg_content = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1020 730" width="1020" height="730" style="background:#ffffff; font-family:'Segoe UI', -apple-system, BlinkMacSystemFont, Roboto, Helvetica, Arial, sans-serif;">
  <defs>
    <filter id="shadow" x="-2%" y="-1%" width="104%" height="104%" filterUnits="userSpaceOnUse">
      <feDropShadow dx="0" dy="2" stdDeviation="4" flood-color="#0f172a" flood-opacity="0.06"/>
    </filter>
    <linearGradient id="headerGrad" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" stop-color="#1e3a8a"/>
      <stop offset="100%" stop-color="#2563eb"/>
    </linearGradient>
  </defs>

  <!-- Fundo Geral Branco Acadêmico -->
  <rect width="1020" height="730" fill="#ffffff"/>

  <!-- Cabeçalho do Diagrama (Título para TCC) -->
  <g transform="translate(40, 26)">
    <text x="0" y="20" font-size="20" font-weight="700" fill="#0f172a" letter-spacing="-0.3">Diagrama Entidade-Relacionamento (DER) — NutriScan</text>
    <text x="0" y="40" font-size="12.5" font-weight="500" fill="#64748b">Modelo Físico de Persistência Local • Banco de Dados: <tspan font-family="'Consolas', 'Courier New', monospace" fill="#1e40af" font-weight="600">nutriscan_database</tspan> (SQLite / Room Database v2)</text>
  </g>

  <!-- Container da Tabela Principal recent_products -->
  <g transform="translate(40, 80)" filter="url(#shadow)">
    <!-- Moldura externa -->
    <rect x="0" y="0" width="940" height="490" rx="8" fill="#ffffff" stroke="#cbd5e1" stroke-width="1.2"/>

    <!-- Cabeçalho da Entidade / Tabela -->
    <rect x="0" y="0" width="940" height="44" rx="8" fill="url(#headerGrad)"/>
    <rect x="0" y="34" width="940" height="10" fill="url(#headerGrad)"/>

    <!-- Título da Tabela -->
    <text x="20" y="27" font-size="16" font-weight="700" fill="#ffffff" font-family="'Consolas', 'Courier New', monospace">recent_products</text>
    <text x="210" y="26" font-size="12" font-weight="400" fill="#bfdbfe">«Entidade Room / Tabela SQLite de Histórico de Consultas»</text>
    <rect x="785" y="11" width="135" height="22" rx="4" fill="#1e40af" fill-opacity="0.6" stroke="#60a5fa" stroke-width="0.8"/>
    <text x="852" y="26" font-size="10.5" font-weight="600" fill="#ffffff" text-anchor="middle">Capacidade: 30 itens</text>

    <!-- Cabeçalho das Colunas -->
    <rect x="0" y="44" width="940" height="28" fill="#f8fafc" stroke="#e2e8f0" stroke-width="1"/>
    <text x="20" y="62" font-size="11" font-weight="700" fill="#475569">RESTRIÇÃO</text>
    <text x="115" y="62" font-size="11" font-weight="700" fill="#475569">ATRIBUTO (COLUNA)</text>
    <text x="325" y="62" font-size="11" font-weight="700" fill="#475569">TIPO SQLITE</text>
    <text x="460" y="62" font-size="11" font-weight="700" fill="#475569">DESCRIÇÃO SEMÂNTICA / PAPEL NO SISTEMA</text>

    <!-- Linha 1: ean (Chave Primária - PK) -->
    <rect x="0" y="72" width="940" height="30" fill="#eff6ff"/>
    <line x1="0" y1="102" x2="940" y2="102" stroke="#dbeafe" stroke-width="1"/>
    <rect x="20" y="77" width="34" height="19" rx="3" fill="#dbeafe" stroke="#3b82f6" stroke-width="0.8"/>
    <text x="37" y="90.5" font-size="10" font-weight="800" fill="#1d4ed8" text-anchor="middle">PK</text>
    <text x="115" y="91.5" font-size="12.5" font-weight="700" fill="#1e3a8a" font-family="'Consolas', 'Courier New', monospace">ean</text>
    <text x="325" y="91" font-size="11.5" font-weight="600" fill="#1e40af" font-family="'Consolas', 'Courier New', monospace">TEXT NOT NULL</text>
    <text x="460" y="91" font-size="12" font-weight="600" fill="#1e3a8a">Código de barras do produto (EAN-13 / UPC-A) — Chave Primária única</text>

    <!-- Linha 2: nome -->
    <rect x="0" y="102" width="940" height="28" fill="#ffffff"/>
    <line x1="0" y1="130" x2="940" y2="130" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="120.5" font-size="12" font-weight="600" fill="#334155" font-family="'Consolas', 'Courier New', monospace">nome</text>
    <text x="325" y="120" font-size="11" fill="#64748b" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="120" font-size="11.5" fill="#334155">Nome comercial ou descrição do produto alimentício</text>

    <!-- Linha 3: marca -->
    <rect x="0" y="130" width="940" height="28" fill="#f8fafc"/>
    <line x1="0" y1="158" x2="940" y2="158" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="148.5" font-size="12" font-weight="600" fill="#334155" font-family="'Consolas', 'Courier New', monospace">marca</text>
    <text x="325" y="148" font-size="11" fill="#64748b" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="148" font-size="11.5" fill="#334155">Marca do fabricante do produto</text>

    <!-- Linha 4: image_url -->
    <rect x="0" y="158" width="940" height="28" fill="#ffffff"/>
    <line x1="0" y1="186" x2="940" y2="186" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="176.5" font-size="12" font-weight="600" fill="#334155" font-family="'Consolas', 'Courier New', monospace">image_url</text>
    <text x="325" y="176" font-size="11" fill="#64748b" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="176" font-size="11.5" fill="#334155">URL da fotografia frontal da embalagem</text>

    <!-- Linha 5: categoria -->
    <rect x="0" y="186" width="940" height="28" fill="#f8fafc"/>
    <line x1="0" y1="214" x2="940" y2="214" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="204.5" font-size="12" font-weight="600" fill="#334155" font-family="'Consolas', 'Courier New', monospace">categoria</text>
    <text x="325" y="204" font-size="11" fill="#64748b" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="204" font-size="11.5" fill="#334155">Categoria de classificação no catálogo de alimentos</text>

    <!-- Linha 6: nutri_score -->
    <rect x="0" y="214" width="940" height="28" fill="#ffffff"/>
    <line x1="0" y1="242" x2="940" y2="242" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="232.5" font-size="12" font-weight="600" fill="#334155" font-family="'Consolas', 'Courier New', monospace">nutri_score</text>
    <text x="325" y="232" font-size="11" fill="#64748b" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="232" font-size="11.5" fill="#334155">Classificação nutricional global Nutri-Score (graus A, B, C, D ou E)</text>

    <!-- Linha 7: nova_group -->
    <rect x="0" y="242" width="940" height="28" fill="#f8fafc"/>
    <line x1="0" y1="270" x2="940" y2="270" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="260.5" font-size="12" font-weight="600" fill="#334155" font-family="'Consolas', 'Courier New', monospace">nova_group</text>
    <text x="325" y="260" font-size="11" fill="#64748b" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="260" font-size="11.5" fill="#334155">Classificação NOVA do nível de processamento industrial (grupos 1 a 4)</text>

    <!-- Linha 8: nutrientes (JSON) -->
    <rect x="0" y="270" width="940" height="30" fill="#fffbeb"/>
    <line x1="0" y1="300" x2="940" y2="300" stroke="#fef3c7" stroke-width="1"/>
    <rect x="20" y="275.5" width="46" height="19" rx="3" fill="#fef3c7" stroke="#f59e0b" stroke-width="0.8"/>
    <text x="43" y="289" font-size="9.5" font-weight="700" fill="#b45309" text-anchor="middle">JSON</text>
    <text x="115" y="289.5" font-size="12.5" font-weight="700" fill="#92400e" font-family="'Consolas', 'Courier New', monospace">nutrientes</text>
    <text x="325" y="289" font-size="11" font-weight="600" fill="#b45309" font-family="'Consolas', 'Courier New', monospace">TEXT (JSON)</text>
    <text x="460" y="289" font-size="11.5" font-weight="600" fill="#78350f">Tabela nutricional por 100g/ml (açúcares, gorduras, sódio, kcal) via TypeConverter</text>

    <!-- Linha 9: alertas (JSON) -->
    <rect x="0" y="300" width="940" height="30" fill="#fffbeb"/>
    <line x1="0" y1="330" x2="940" y2="330" stroke="#fef3c7" stroke-width="1"/>
    <rect x="20" y="305.5" width="46" height="19" rx="3" fill="#fef3c7" stroke="#f59e0b" stroke-width="0.8"/>
    <text x="43" y="319" font-size="9.5" font-weight="700" fill="#b45309" text-anchor="middle">JSON</text>
    <text x="115" y="319.5" font-size="12.5" font-weight="700" fill="#92400e" font-family="'Consolas', 'Courier New', monospace">alertas</text>
    <text x="325" y="319" font-size="11" font-weight="600" fill="#b45309" font-family="'Consolas', 'Courier New', monospace">TEXT (JSON)</text>
    <text x="460" y="319" font-size="11.5" font-weight="600" fill="#78350f">Lista de selos de rotulagem frontal ANVISA (RDC 429/2020) via TypeConverter</text>

    <!-- Linha 10: scanned_at (Timestamp) -->
    <rect x="0" y="330" width="940" height="28" fill="#ffffff"/>
    <line x1="0" y1="358" x2="940" y2="358" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="348.5" font-size="12" font-weight="600" fill="#334155" font-family="'Consolas', 'Courier New', monospace">scanned_at</text>
    <text x="325" y="348" font-size="11" fill="#64748b" font-family="'Consolas', 'Courier New', monospace">INTEGER NOT NULL</text>
    <text x="460" y="348" font-size="11.5" fill="#334155">Data e horário da última consulta (timestamp epoch Unix em milissegundos)</text>

    <!-- Divisor / Agrupamento de Atributos Complementares -->
    <rect x="0" y="358" width="940" height="20" fill="#f1f5f9"/>
    <line x1="0" y1="378" x2="940" y2="378" stroke="#e2e8f0" stroke-width="1"/>
    <text x="20" y="372" font-size="9.5" font-weight="700" fill="#64748b" letter-spacing="0.5">CAMPOS COMPLEMENTARES DA IMPLEMENTAÇÃO</text>

    <!-- Linha 11: image_nutrition_url -->
    <rect x="0" y="378" width="940" height="28" fill="#ffffff"/>
    <line x1="0" y1="406" x2="940" y2="406" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="396.5" font-size="11.5" font-weight="500" fill="#475569" font-family="'Consolas', 'Courier New', monospace">image_nutrition_url</text>
    <text x="325" y="396" font-size="11" fill="#94a3b8" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="396" font-size="11" fill="#64748b">URL da fotografia do rótulo da tabela nutricional</text>

    <!-- Linha 12: liquido -->
    <rect x="0" y="406" width="940" height="28" fill="#f8fafc"/>
    <line x1="0" y1="434" x2="940" y2="434" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="424.5" font-size="11.5" font-weight="500" fill="#475569" font-family="'Consolas', 'Courier New', monospace">liquido</text>
    <text x="325" y="424" font-size="11" fill="#94a3b8" font-family="'Consolas', 'Courier New', monospace">INTEGER NOT NULL</text>
    <text x="460" y="424" font-size="11" fill="#64748b">Indicador booleano de consistência (0 = Sólido, 1 = Líquido para limiares ANVISA)</text>

    <!-- Linha 13: ingredientes -->
    <rect x="0" y="434" width="940" height="28" fill="#ffffff"/>
    <line x1="0" y1="462" x2="940" y2="462" stroke="#f1f5f9" stroke-width="1"/>
    <text x="115" y="452.5" font-size="11.5" font-weight="500" fill="#475569" font-family="'Consolas', 'Courier New', monospace">ingredientes</text>
    <text x="325" y="452" font-size="11" fill="#94a3b8" font-family="'Consolas', 'Courier New', monospace">TEXT</text>
    <text x="460" y="452" font-size="11" fill="#64748b">Lista textual completa de ingredientes informada na embalagem</text>

    <!-- Linha 14: auditado_via_rotulo_oficial -->
    <rect x="0" y="462" width="940" height="28" rx="8" fill="#f8fafc"/>
    <text x="115" y="480.5" font-size="11.5" font-weight="500" fill="#475569" font-family="'Consolas', 'Courier New', monospace">auditado_via_rotulo_oficial</text>
    <text x="325" y="480" font-size="11" fill="#94a3b8" font-family="'Consolas', 'Courier New', monospace">INTEGER NOT NULL</text>
    <text x="460" y="480" font-size="11" fill="#64748b">Flag booleana indicando auditoria por rótulo oficial do fabricante</text>
  </g>

  <!-- Painel de Notas de Engenharia e Regras de Persistência (Três Cards Lado a Lado) -->
  <g transform="translate(40, 588)">
    <!-- Card 1: Chave Primária e Reescaneamento -->
    <g transform="translate(0, 0)">
      <rect x="0" y="0" width="300" height="114" rx="6" fill="#f8fafc" stroke="#cbd5e1" stroke-width="1"/>
      <rect x="0" y="0" width="300" height="26" rx="6" fill="#eff6ff"/>
      <rect x="0" y="20" width="300" height="6" fill="#eff6ff"/>
      <line x1="0" y1="26" x2="300" y2="26" stroke="#dbeafe" stroke-width="1"/>
      <rect x="10" y="5" width="28" height="16" rx="3" fill="#dbeafe" stroke="#3b82f6" stroke-width="0.8"/>
      <text x="24" y="16.5" font-size="9" font-weight="800" fill="#1d4ed8" text-anchor="middle">PK</text>
      <text x="45" y="17" font-size="11" font-weight="700" fill="#1e3a8a">CHAVE PRIMÁRIA &amp; REESCAN</text>
      <text x="12" y="44" font-size="10.5" fill="#334155">• O atributo <tspan font-family="'Consolas', monospace" font-weight="600">ean</tspan> é identificador único.</text>
      <text x="12" y="62" font-size="10.5" fill="#334155">• Reescaneamentos atualizam o registro</text>
      <text x="12" y="80" font-size="10.5" fill="#334155">  (<tspan font-style="italic">REPLACE</tspan>) e renovam o <tspan font-family="'Consolas', monospace" font-weight="600">scanned_at</tspan>.</text>
      <text x="12" y="98" font-size="10.5" fill="#334155">• Não ocorrem registros duplicados.</text>
    </g>

    <!-- Card 2: Serialização JSON (TypeConverters) -->
    <g transform="translate(320, 0)">
      <rect x="0" y="0" width="300" height="114" rx="6" fill="#f8fafc" stroke="#cbd5e1" stroke-width="1"/>
      <rect x="0" y="0" width="300" height="26" rx="6" fill="#fffbeb"/>
      <rect x="0" y="20" width="300" height="6" fill="#fffbeb"/>
      <line x1="0" y1="26" x2="300" y2="26" stroke="#fef3c7" stroke-width="1"/>
      <rect x="10" y="5" width="34" height="16" rx="3" fill="#fef3c7" stroke="#f59e0b" stroke-width="0.8"/>
      <text x="27" y="16.5" font-size="8.5" font-weight="800" fill="#b45309" text-anchor="middle">JSON</text>
      <text x="50" y="17" font-size="11" font-weight="700" fill="#92400e">SERIALIZAÇÃO TYPECONVERTERS</text>
      <text x="12" y="44" font-size="10.5" fill="#334155">• <tspan font-family="'Consolas', monospace" font-weight="600">nutrientes</tspan> e <tspan font-family="'Consolas', monospace" font-weight="600">alertas</tspan> em texto JSON.</text>
      <text x="12" y="62" font-size="10.5" fill="#334155">• Conversores Gson (<tspan font-family="'Consolas', monospace">Converters.java</tspan>).</text>
      <text x="12" y="80" font-size="10.5" fill="#334155">• Dispensa tabelas associativas filhas.</text>
      <text x="12" y="98" font-size="10.5" fill="#334155">• Viabiliza leitura completa 100% offline.</text>
    </g>

    <!-- Card 3: Poda Atômica (Capacidade Máxima 30) -->
    <g transform="translate(640, 0)">
      <rect x="0" y="0" width="300" height="114" rx="6" fill="#f8fafc" stroke="#cbd5e1" stroke-width="1"/>
      <rect x="0" y="0" width="300" height="26" rx="6" fill="#f0fdf4"/>
      <rect x="0" y="20" width="300" height="6" fill="#f0fdf4"/>
      <line x1="0" y1="26" x2="300" y2="26" stroke="#dcfce7" stroke-width="1"/>
      <rect x="10" y="5" width="28" height="16" rx="3" fill="#dcfce7" stroke="#16a34a" stroke-width="0.8"/>
      <text x="24" y="16.5" font-size="8.5" font-weight="800" fill="#15803d" text-anchor="middle">DAO</text>
      <text x="45" y="17" font-size="11" font-weight="700" fill="#166534">PODA ATÔMICA (MAX 30)</text>
      <text x="12" y="44" font-size="10.5" fill="#334155">• Transação <tspan font-family="'Consolas', monospace" font-weight="600">insertAndPrune()</tspan> no DAO.</text>
      <text x="12" y="62" font-size="10.5" fill="#334155">• Preserva estritamente até 30 registros.</text>
      <text x="12" y="80" font-size="10.5" fill="#334155">• Exclusão automática de excedentes.</text>
      <text x="12" y="98" font-size="10.5" fill="#334155">• Ordenação por <tspan font-family="'Consolas', monospace" font-weight="600">scanned_at DESC</tspan>.</text>
    </g>
  </g>
</svg>"""
    return svg_content

def generate_plantuml():
    puml_content = """@startuml diagrama_er_nutriscan
' ==============================================================================
' Diagrama Entidade-Relacionamento (DER) — NutriScan
' Banco de Dados Local: nutriscan_database (SQLite via Room Database)
' Tabela Principal: recent_products (Histórico dos 30 produtos mais recentes)
' ==============================================================================

!theme plain
skinparam roundCorner 4
skinparam defaultFontName Arial
skinparam defaultFontSize 11
skinparam backgroundColor White

skinparam entity {
  BackgroundColor White
  BorderColor #1E3A8A
  BorderThickness 1.5
  HeaderBackgroundColor #1E3A8A
  FontColor #FFFFFF
  FontStyle bold
}

skinparam note {
  BackgroundColor #F8FAFC
  BorderColor #CBD5E1
  FontSize 10
  FontColor #334155
}

entity "recent_products" as recent_products {
  * **ean** : TEXT <<PK>> [NOT NULL]
  --
  * nome : TEXT
  * marca : TEXT
  * image_url : TEXT
  * categoria : TEXT
  * nutri_score : TEXT
  * nova_group : TEXT
  * **nutrientes** : TEXT <<JSON>>
  * **alertas** : TEXT <<JSON>>
  * **scanned_at** : INTEGER [NOT NULL]
  --
  image_nutrition_url : TEXT
  liquido : INTEGER [NOT NULL]
  ingredientes : TEXT
  auditado_via_rotulo_oficial : INTEGER [NOT NULL]
}

note right of recent_products
  **Regras de Persistência (Room / SQLite):**
  • **PK (ean):** Código de barras único. Reescaneamentos
    atualizam o registro (OnConflictStrategy.REPLACE).
  • **JSON:** 'nutrientes' e 'alertas' são serializados via
    TypeConverters (Gson) em colunas TEXT.
  • **Poda Atômica:** O método insertAndPrune() restringe
    o histórico estritamente aos 30 itens mais recentes
    ordenados por 'scanned_at' DESC.
end note

@enduml
"""
    return puml_content

def main():
    os.makedirs("docs", exist_ok=True)

    # 1. Salvar SVG
    svg_code = generate_svg()
    svg_path = os.path.join("docs", "diagrama_er.svg")
    with open(svg_path, "w", encoding="utf-8") as f:
        f.write(svg_code)
    print(f"Salvo: {svg_path}")

    # 2. Salvar PlantUML
    puml_code = generate_plantuml()
    puml_path = os.path.join("docs", "diagrama_er.puml")
    with open(puml_path, "w", encoding="utf-8") as f:
        f.write(puml_code)
    print(f"Salvo: {puml_path}")

    # 3. Gerar HTML temporário para renderização em alta resolução
    html_path = os.path.join("docs", "render_der_temp.html")
    html_content = f"""<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<style>
  * {{ box-sizing: border-box; }}
  body {{
    margin: 0;
    padding: 0;
    background: #ffffff;
    display: flex;
    justify-content: flex-start;
    align-items: flex-start;
  }}
</style>
</head>
<body>
{svg_code}
</body>
</html>"""
    with open(html_path, "w", encoding="utf-8") as f:
        f.write(html_content)

    # 4. Renderizar PNG via Edge headless em escala 3x (300 DPI equivalente)
    raw_png_path = os.path.join("docs", "raw_der.png")
    final_png_path = os.path.join("docs", "diagrama_er.png")

    edge_bin = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
    abs_html = os.path.abspath(html_path)
    abs_raw_png = os.path.abspath(raw_png_path)

    cmd = [
        edge_bin,
        "--headless",
        "--disable-gpu",
        "--force-device-scale-factor=3",
        "--window-size=1060,780",
        f"--screenshot={abs_raw_png}",
        abs_html
    ]

    print("Renderizando PNG em alta resolução (3x scale)...")
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0:
        print("Erro ao executar Edge:", res.stderr)
        return

    # 5. Cortar imagem para as dimensões exatas com Pillow
    if os.path.exists(raw_png_path):
        img = Image.open(raw_png_path)
        crop_box = (0, 0, min(img.width, 1020 * 3), min(img.height, 730 * 3))
        cropped = img.crop(crop_box)
        cropped.save(final_png_path, "PNG", dpi=(300, 300))
        print(f"Salvo: {final_png_path} ({cropped.width}x{cropped.height}px, 300 DPI)")
        os.remove(raw_png_path)
        os.remove(html_path)

if __name__ == "__main__":
    main()
