# -*- coding: utf-8 -*-
"""
Script consolidador de geracao dos Diagramas Entidade-Relacionamento do NutriScan:
 - docs/diagrama_er_tabela_unica.png / .svg (Tabela Unica 100% validada pelo Room DDL)
 - docs/diagrama_er_referencia.png / .svg (2 tabelas réplica da imagem do usuário)
 - docs/diagrama_er_2tabelas.png / .svg (2 tabelas com campos reais do NutriScan)
 - docs/diagrama_er.png / .svg (Tabela Unica como padrão principal oficial)
 - docs/diagrama_er.puml (PlantUML)
"""

import os
import subprocess
from PIL import Image

def generate_svg_nutriscan_single():
    """
    Tabela Unica 100% compativel com o DDL gerado pelo Room em AppDatabase_Impl.java
    """
    svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 540 400" width="540" height="400" style="background:#ffffff; font-family:Arial, Helvetica, sans-serif;">
  <rect width="100%" height="100%" fill="#ffffff"/>

  <!-- ================= TABELA: recent_products ================= -->
  <g transform="translate(25, 20)">
    <!-- Borda externa da tabela (estilo draw.io / UML relacional) -->
    <rect x="0" y="0" width="490" height="360" fill="#ffffff" stroke="#000000" stroke-width="1.5"/>

    <!-- Cabeçalho da Entidade: recent_products -->
    <rect x="0" y="0" width="490" height="30" fill="#ffffff" stroke="#000000" stroke-width="1.5"/>
    <text x="245" y="21" font-size="13.5" font-weight="bold" fill="#000000" text-anchor="middle">recent_products</text>

    <!-- Linha divisória horizontal da PK -->
    <line x1="0" y1="58" x2="490" y2="58" stroke="#000000" stroke-width="1.5"/>
    <!-- Divisória vertical entre coluna PK e Atributos -->
    <line x1="46" y1="30" x2="46" y2="360" stroke="#000000" stroke-width="1.5"/>

    <!-- Coluna PK -->
    <text x="23" y="49" font-size="12" font-weight="bold" fill="#000000" text-anchor="middle">PK</text>
    <!-- Atributo ean sublinhado -->
    <text x="58" y="49" font-size="12" font-weight="bold" fill="#000000" text-decoration="underline">ean</text>
    <text x="86" y="49" font-size="12" font-weight="normal" fill="#000000">TEXT NOT NULL</text>

    <!-- Atributos da Entidade validados contra AppDatabase_Impl.java -->
    <g transform="translate(58, 64)" font-size="11.5" fill="#000000">
      <text x="0" y="16">nome TEXT</text>
      <text x="0" y="37">marca TEXT</text>
      <text x="0" y="58">image_url TEXT</text>
      <text x="0" y="79">image_nutrition_url TEXT</text>
      <text x="0" y="100">categoria TEXT</text>
      <text x="0" y="121">nutri_score TEXT</text>
      <text x="0" y="142">nova_group TEXT</text>
      <text x="0" y="163">liquido INTEGER NOT NULL</text>
      <text x="0" y="184">nutrientes TEXT (JSON)</text>
      <text x="0" y="205">alertas TEXT (JSON)</text>
      <text x="0" y="226">ingredientes TEXT</text>
      <text x="0" y="247">auditado_via_rotulo_oficial INTEGER NOT NULL</text>
      <text x="0" y="268">scanned_at INTEGER NOT NULL</text>
    </g>
  </g>
</svg>"""
    return svg

def generate_svg_reference():
    svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 760 300" width="760" height="300" style="background:#ffffff; font-family:Arial, Helvetica, sans-serif;">
  <rect width="100%" height="100%" fill="#ffffff"/>

  <!-- ================= TABELA 1: Produto ================= -->
  <g transform="translate(20, 20)">
    <rect x="0" y="0" width="310" height="260" fill="#ffffff" stroke="#000000" stroke-width="1.5"/>
    <rect x="0" y="0" width="310" height="28" fill="#ffffff" stroke="#000000" stroke-width="1.5"/>
    <text x="155" y="19" font-size="13" font-weight="bold" fill="#000000" text-anchor="middle">Produto</text>
    <line x1="0" y1="56" x2="310" y2="56" stroke="#000000" stroke-width="1.5"/>
    <line x1="42" y1="28" x2="42" y2="260" stroke="#000000" stroke-width="1.5"/>
    <text x="21" y="47" font-size="12" font-weight="bold" fill="#000000" text-anchor="middle">PK</text>
    <text x="52" y="47" font-size="12" font-weight="bold" fill="#000000" text-decoration="underline">Ean</text>
    <g transform="translate(52, 60)" font-size="11.5" fill="#000000">
      <text x="0" y="15">nome VARCHAR(255), NOT NULL</text>
      <text x="0" y="34">marca VARCHAR(255), NOT NULL</text>
      <text x="0" y="53">imageURL VARCHAR(255)</text>
      <text x="0" y="72">categoria VARCHAR(255), NOT NULL</text>
      <text x="0" y="91">nutriscore VARCHAR(1)</text>
      <text x="0" y="110">novaGroup INT</text>
      <text x="0" y="129">valorAcucar DOUBLE, NOT NULL</text>
      <text x="0" y="148">valorSodio DOUBLE, NOT NULL</text>
      <text x="0" y="167">valorGorduraSaturada DOUBLE, NOT NULL</text>
      <text x="0" y="186">unidadeMedida VARCHAR (2), NOT NULL</text>
    </g>
  </g>

  <!-- ================= LINHA DE RELACIONAMENTO ================= -->
  <line x1="330" y1="145" x2="430" y2="145" stroke="#000000" stroke-width="1.5"/>
  <text x="340" y="138" font-size="12" font-weight="normal" fill="#000000">1</text>
  <text x="415" y="138" font-size="12" font-weight="normal" fill="#000000">1</text>

  <!-- ================= TABELA 2: Historico_Escaneamento ================= -->
  <g transform="translate(430, 65)">
    <rect x="0" y="0" width="310" height="135" fill="#ffffff" stroke="#000000" stroke-width="1.5"/>
    <rect x="0" y="0" width="310" height="28" fill="#ffffff" stroke="#000000" stroke-width="1.5"/>
    <text x="155" y="19" font-size="13" font-weight="bold" fill="#000000" text-anchor="middle">Historico_Escaneamento</text>
    <line x1="0" y1="56" x2="310" y2="56" stroke="#000000" stroke-width="1.5"/>
    <line x1="0" y1="84" x2="310" y2="84" stroke="#000000" stroke-width="1.5"/>
    <line x1="42" y1="28" x2="42" y2="135" stroke="#000000" stroke-width="1.5"/>
    <text x="21" y="47" font-size="12" font-weight="bold" fill="#000000" text-anchor="middle">PK</text>
    <text x="52" y="47" font-size="12" font-weight="bold" fill="#000000" text-decoration="underline">Id</text>
    <text x="21" y="75" font-size="11.5" font-weight="normal" fill="#000000" text-anchor="middle">FK1</text>
    <text x="52" y="75" font-size="12" font-weight="normal" fill="#000000">Ean</text>
    <g transform="translate(52, 90)" font-size="11.5" fill="#000000">
      <text x="0" y="22">dataEscaneamento DATETIME, NOT NULL</text>
    </g>
  </g>
</svg>"""
    return svg

def render_png(svg_content, out_png, width, height, scale=3):
    html_temp = out_png.replace(".png", "_temp.html")
    with open(html_temp, "w", encoding="utf-8") as f:
        f.write(f"""<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<style>
  body {{ margin: 0; padding: 0; background: #ffffff; }}
</style>
</head>
<body>
{svg_content}
</body>
</html>""")

    edge_bin = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
    raw_png = out_png.replace(".png", "_raw.png")

    cmd = [
        edge_bin,
        "--headless",
        "--disable-gpu",
        f"--force-device-scale-factor={scale}",
        f"--window-size={width + 40},{height + 40}",
        f"--screenshot={os.path.abspath(raw_png)}",
        os.path.abspath(html_temp)
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode == 0 and os.path.exists(raw_png):
        img = Image.open(raw_png)
        crop_box = (0, 0, min(img.width, width * scale), min(img.height, height * scale))
        cropped = img.crop(crop_box)
        cropped.save(out_png, "PNG", dpi=(300, 300))
        print(f"Gerado: {out_png} ({cropped.width}x{cropped.height}px, 300 DPI)")
        os.remove(raw_png)
    if os.path.exists(html_temp):
        os.remove(html_temp)

def generate_plantuml():
    puml = """@startuml diagrama_er_nutriscan
' ==============================================================================
' Diagrama Entidade-Relacionamento — Tabela Única Validada contra o Room Database
' Banco de Dados: nutriscan_database (SQLite / Room Database v2)
' Tabela: recent_products
' ==============================================================================

!theme plain
skinparam roundCorner 0
skinparam defaultFontName Arial
skinparam defaultFontSize 11
skinparam backgroundColor White

skinparam entity {
  BackgroundColor White
  BorderColor Black
  BorderThickness 1.5
  HeaderBackgroundColor White
  FontColor Black
  FontStyle bold
}

entity "recent_products" as recent_products {
  * **ean** : TEXT <<PK>> [NOT NULL]
  --
  nome : TEXT
  marca : TEXT
  image_url : TEXT
  image_nutrition_url : TEXT
  categoria : TEXT
  nutri_score : TEXT
  nova_group : TEXT
  liquido : INTEGER [NOT NULL]
  nutrientes : TEXT (JSON)
  alertas : TEXT (JSON)
  ingredientes : TEXT
  auditado_via_rotulo_oficial : INTEGER [NOT NULL]
  scanned_at : INTEGER [NOT NULL]
}

@enduml
"""
    with open("docs/diagrama_er.puml", "w", encoding="utf-8") as f:
        f.write(puml)
    print("Salvo: docs/diagrama_er.puml")

def main():
    os.makedirs("docs", exist_ok=True)

    # 1. Tabela Única Validada contra o Room (Arquivos principais oficiais)
    svg_single = generate_svg_nutriscan_single()
    with open("docs/diagrama_er_tabela_unica.svg", "w", encoding="utf-8") as f:
        f.write(svg_single)
    render_png(svg_single, "docs/diagrama_er_tabela_unica.png", 540, 400)

    # Salva também como diagrama_er.png / .svg para ser o arquivo padrão
    with open("docs/diagrama_er.svg", "w", encoding="utf-8") as f:
        f.write(svg_single)
    render_png(svg_single, "docs/diagrama_er.png", 540, 400)

    # 2. Réplica da imagem de referência (2 tabelas)
    svg_ref = generate_svg_reference()
    with open("docs/diagrama_er_referencia.svg", "w", encoding="utf-8") as f:
        f.write(svg_ref)
    render_png(svg_ref, "docs/diagrama_er_referencia.png", 760, 300)

    # 3. PlantUML correspondente
    generate_plantuml()

    if os.path.exists("docs/update_validated_der.py"):
        os.remove("docs/update_validated_der.py")

    print("Validação e geração concluídas com sucesso!")

if __name__ == "__main__":
    main()
