package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.SavedRecipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SavedRecipeRepository extends JpaRepository<SavedRecipe, Long> {

    List<SavedRecipe> findAllByOrderByFavoriteDescNameAsc();
}
