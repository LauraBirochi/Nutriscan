package br.edu.scanner.data.mapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import br.edu.scanner.data.local.entity.RecentProductEntity;
import br.edu.scanner.model.Produto;

/**
 * Mapeador entre o modelo de domínio (Produto) e a entidade de banco local do Room (RecentProductEntity).
 */
public final class RecentProductMapper {

    private RecentProductMapper() {
        // Construtor privado para classe utilitária
    }

    public static RecentProductEntity toEntity(Produto produto) {
        if (produto == null) {
            return null;
        }

        long timestamp = produto.getScannedAt() > 0 ? produto.getScannedAt() : System.currentTimeMillis();

        return new RecentProductEntity(
                produto.getEan(),
                produto.getNome(),
                produto.getMarca(),
                produto.getImageUrl(),
                produto.getImageNutritionUrl(),
                produto.getCategoria(),
                produto.getNutriScore(),
                produto.getNovaGroup(),
                produto.isLiquido(),
                produto.getNutrientes(),
                produto.getAlertas(),
                produto.getIngredientes(),
                false,
                timestamp
        );
    }

    public static Produto toDomain(RecentProductEntity entity) {
        if (entity == null) {
            return null;
        }

        Produto produto = new Produto(
                entity.getEan(),
                entity.getNome(),
                entity.getMarca(),
                entity.getImageUrl(),
                entity.getImageNutritionUrl(),
                entity.getCategoria(),
                entity.getNutriScore(),
                entity.getNovaGroup(),
                entity.isLiquido(),
                entity.getNutrientes(),
                entity.getAlertas(),
                entity.getIngredientes()
        );
        produto.setScannedAt(entity.getScannedAt());
        return produto;
    }

    public static List<Produto> toDomainList(List<RecentProductEntity> entities) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }

        List<Produto> produtos = new ArrayList<>(entities.size());
        for (RecentProductEntity entity : entities) {
            if (entity != null) {
                produtos.add(toDomain(entity));
            }
        }
        return produtos;
    }
}

