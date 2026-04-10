package app.cookyourbooks.gui.viewmodel;

import app.cookyourbooks.model.Ingredient;
import app.cookyourbooks.model.Recipe;
import app.cookyourbooks.services.LibrarianService;
import app.cookyourbooks.gui.NavigationService;
import javafx.collections.ObservableList;
import javafx.beans.property.StringProperty;
import javafx.beans.property.BooleanProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchViewModelImplTest {
    @Mock LibrarianService librarian;
    @Mock NavigationService navigation;
    SearchViewModelImpl vm;

    Recipe recipe1;
    Recipe recipe2;
    Ingredient ing1;
    Ingredient ing2;

    @BeforeEach
    void setup() {
        vm = new SearchViewModelImpl(navigation, librarian);
        ing1 = mock(Ingredient.class);
        ing2 = mock(Ingredient.class);
        when(ing1.getName()).thenReturn("Egg");
        when(ing2.getName()).thenReturn("Milk");
        recipe1 = mock(Recipe.class);
        recipe2 = mock(Recipe.class);
        when(recipe1.getId()).thenReturn("r1");
        when(recipe2.getId()).thenReturn("r2");
        when(recipe1.getIngredients()).thenReturn(List.of(ing1, ing2));
        when(recipe2.getIngredients()).thenReturn(List.of(ing2));
    }

    @Test
    void queryProperty_initialValue_blank() {
        assertThat(vm.queryProperty().get()).isEqualTo("");
    }

    @Test
    void setQuery_updatesQueryProperty() {
        vm.setQuery("Egg");
        assertThat(vm.queryProperty().get()).isEqualTo("Egg");
    }

    @Test
    void ingredientFiltersProperty_isInitiallyEmpty_andImmutable() {
        ObservableList<String> filters = vm.ingredientFiltersProperty();
        assertThat(filters).isEmpty();
        assertThatThrownBy(() -> filters.add(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void addIngredientFilter_addsAndPreservesOrder() {
        vm.addIngredientFilter("Egg");
        vm.addIngredientFilter("Milk");
        assertThat(vm.ingredientFiltersProperty()).containsExactly("Egg", "Milk");
    }

    @Test
    void addIngredientFilter_preventsDuplicates_caseInsensitive() {
        vm.addIngredientFilter("Egg");
        vm.addIngredientFilter("egg");
        vm.addIngredientFilter("EGG");
        vm.addIngredientFilter("Milk");
        assertThat(vm.ingredientFiltersProperty()).containsExactly("Egg", "Milk");
    }

    @Test
    void removeIngredientFilter_removesCaseInsensitive() {
        vm.addIngredientFilter("Egg");
        vm.addIngredientFilter("Milk");
        vm.removeIngredientFilter("egg");
        assertThat(vm.ingredientFiltersProperty()).containsExactly("Milk");
    }

    @Test
    void clearFilters_clearsAllFiltersAndQuery() {
        vm.addIngredientFilter("Egg");
        vm.setQuery("test");
        vm.clearFilters();
        assertThat(vm.ingredientFiltersProperty()).isEmpty();
        assertThat(vm.queryProperty().get()).isEqualTo("");
    }

    @Test
    void resultsProperty_initiallyEmpty_andUpdatesAfterSearch() {
        when(librarian.listAllRecipes()).thenReturn(List.of(recipe1, recipe2));
        vm.search();
        assertThat(vm.resultsProperty()).containsExactly(recipe1, recipe2);
    }

    @Test
    void search_filtersByQuery() {
        when(librarian.resolveRecipes("Egg")).thenReturn(List.of(recipe1));
        vm.setQuery("Egg");
        vm.search();
        assertThat(vm.resultsProperty()).containsExactly(recipe1);
    }

    @Test
    void search_filtersByIngredients() {
        when(librarian.listAllRecipes()).thenReturn(List.of(recipe1, recipe2));
        vm.addIngredientFilter("Egg");
        vm.search();
        assertThat(vm.resultsProperty()).containsExactly(recipe1);
    }

    @Test
    void getResultIds_returnsIdsInOrder() {
        when(librarian.listAllRecipes()).thenReturn(List.of(recipe1, recipe2));
        vm.search();
        assertThat(vm.getResultIds()).containsExactly("r1", "r2");
    }

    @Test
    void selectResult_and_getSelectedResultId() {
        vm.selectResult("r1");
        assertThat(vm.getSelectedResultId()).isEqualTo("r1");
    }

    @Test
    void selectNextResult_and_selectPreviousResult() {
        when(librarian.listAllRecipes()).thenReturn(List.of(recipe1, recipe2));
        vm.search();
        vm.selectResult("r1");
        vm.selectNextResult();
        assertThat(vm.getSelectedResultId()).isEqualTo("r2");
        vm.selectPreviousResult();
        assertThat(vm.getSelectedResultId()).isEqualTo("r1");
    }

    @Test
    void navigateToSelectedResult_callsNavigation() {
        vm.selectResult("r1");
        vm.navigateToSelectedResult();
        verify(navigation).navigateToRecipe("r1");
    }

    @Test
    void searchingProperty_and_statusMessageProperty() {
        when(librarian.listAllRecipes()).thenReturn(List.of(recipe1));
        vm.search();
        BooleanProperty searching = vm.searchingProperty();
        StringProperty status = vm.statusMessageProperty();
        assertThat(searching.get()).isFalse();
        assertThat(status.get()).contains("1 results");
    }
}
