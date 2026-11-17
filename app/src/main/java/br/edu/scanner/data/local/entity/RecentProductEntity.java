package br.edu.scanner.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.List;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;

/**
 * Entidade Room que representa o snapshot de um produto alimentício escaneado recentemente.
 * Armazena até 30 registros com poda atômica por data/hora de escaneamento.
 */
@Entity(tableName = "recent_products")
public class RecentProductEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "ean")
    private String ean;

    @ColumnInfo(name = "nome")
    private String nome;

    @ColumnInfo(name = "marca")
    private String marca;

    @ColumnInfo(name = "image_url")
    private String imageUrl;

    @ColumnInfo(name = "image_nutrition_url")
    private String imageNutritionUrl;

    @ColumnInfo(name = "categoria")
    private String categoria;

    @ColumnInfo(name = "nutri_score")
    private String nutriScore;

    @ColumnInfo(name = "nova_group")
    private String novaGroup;

    @ColumnInfo(name = "liquido")
    private boolean liquido;

    @ColumnInfo(name = "nutrientes")
    private Nutrientes nutrientes;

    @ColumnInfo(name = "alertas")
    private List<Alerta> alertas;

    @ColumnInfo(name = "ingredientes")
    private String ingredientes;

    @ColumnInfo(name = "auditado_via_rotulo_oficial")
    private boolean auditadoViaRotuloOficial;

    @ColumnInfo(name = "scanned_at")
    private long scannedAt;

    public RecentProductEntity(
            @NonNull String ean,
            String nome,
            String marca,
            String imageUrl,
            String imageNutritionUrl,
            String categoria,
            String nutriScore,
            String novaGroup,
            boolean liquido,
            Nutrientes nutrientes,
            List<Alerta> alertas,
            String ingredientes,
            boolean auditadoViaRotuloOficial,
            long scannedAt
    ) {
        this.ean = ean;
        this.nome = nome;
        this.marca = marca;
        this.imageUrl = imageUrl;
        this.imageNutritionUrl = imageNutritionUrl;
        this.categoria = categoria;
        this.nutriScore = nutriScore;
        this.novaGroup = novaGroup;
        this.liquido = liquido;
        this.nutrientes = nutrientes;
        this.alertas = alertas;
        this.ingredientes = ingredientes;
        this.auditadoViaRotuloOficial = auditadoViaRotuloOficial;
        this.scannedAt = scannedAt;
    }

    @androidx.room.Ignore
    public RecentProductEntity(
            @NonNull String ean,
            String nome,
            String marca,
            String imageUrl,
            String imageNutritionUrl,
            String categoria,
            String nutriScore,
            String novaGroup,
            boolean liquido,
            Nutrientes nutrientes,
            List<Alerta> alertas,
            boolean auditadoViaRotuloOficial,
            long scannedAt
    ) {
        this(ean, nome, marca, imageUrl, imageNutritionUrl, categoria, nutriScore, novaGroup, liquido, nutrientes, alertas, null, auditadoViaRotuloOficial, scannedAt);
    }

    @NonNull
    public String getEan() {
        return ean;
    }

    public void setEan(@NonNull String ean) {
        this.ean = ean;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getImageNutritionUrl() {
        return imageNutritionUrl;
    }

    public void setImageNutritionUrl(String imageNutritionUrl) {
        this.imageNutritionUrl = imageNutritionUrl;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public String getNutriScore() {
        return nutriScore;
    }

    public void setNutriScore(String nutriScore) {
        this.nutriScore = nutriScore;
    }

    public String getNovaGroup() {
        return novaGroup;
    }

    public void setNovaGroup(String novaGroup) {
        this.novaGroup = novaGroup;
    }

    public boolean isLiquido() {
        return liquido;
    }

    public void setLiquido(boolean liquido) {
        this.liquido = liquido;
    }

    public Nutrientes getNutrientes() {
        return nutrientes;
    }

    public void setNutrientes(Nutrientes nutrientes) {
        this.nutrientes = nutrientes;
    }

    public List<Alerta> getAlertas() {
        return alertas;
    }

    public void setAlertas(List<Alerta> alertas) {
        this.alertas = alertas;
    }

    public String getIngredientes() {
        return ingredientes;
    }

    public void setIngredientes(String ingredientes) {
        this.ingredientes = ingredientes;
    }

    public boolean isAuditadoViaRotuloOficial() {
        return auditadoViaRotuloOficial;
    }

    public void setAuditadoViaRotuloOficial(boolean auditadoViaRotuloOficial) {
        this.auditadoViaRotuloOficial = auditadoViaRotuloOficial;
    }

    public long getScannedAt() {
        return scannedAt;
    }

    public void setScannedAt(long scannedAt) {
        this.scannedAt = scannedAt;
    }
}

