package app.cookyourbooks.gui.viewmodel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import org.jspecify.annotations.Nullable;

import app.cookyourbooks.gui.BackgroundTaskRunner;
import app.cookyourbooks.gui.NavigationService;
import app.cookyourbooks.model.Ingredient;
import app.cookyourbooks.model.Recipe;
import app.cookyourbooks.services.LibrarianService;

public class SearchViewModelImpl implements SearchViewModel {

  SimpleStringProperty query = new SimpleStringProperty("");

  ObservableList<Recipe> results = FXCollections.observableArrayList();

  ObservableList<String> ingredients = FXCollections.observableArrayList();

  SimpleBooleanProperty searching = new SimpleBooleanProperty(false);

  SimpleStringProperty status = new SimpleStringProperty("");

  @Nullable String resultId;

  private final ScheduledExecutorService debounceExecutor =
      Executors.newSingleThreadScheduledExecutor();
  @Nullable private ScheduledFuture<?> pendingSearch;

  private final NavigationService navi;
  private final LibrarianService libr;

  public SearchViewModelImpl(NavigationService navigation, LibrarianService librarian) {
    this.navi = navigation;
    this.libr = librarian;
  }

  public BooleanProperty searchingProperty() {
    return searching;
  }

  public StringProperty statusMessageProperty() {
    return status;
  }

  public ObservableList<String> ingredientFiltersProperty() {
    return ingredients;
  }

  public ObservableList<Recipe> resultsProperty() {
    return results;
  }

  public StringProperty queryProperty() {
    return query;
  }

  public List<String> getIngredientFilters() {
    return ingredients;
  }

  public List<String> getResultIds() {
    return results.stream().map(Recipe::getId).toList();
  }

  public String getQuery() {
    return query.get();
  }

  public boolean isSearching() {
    return searching.get();
  }

  public String getStatusMessage() {
    return status.get();
  }

  public @Nullable String getSelectedResultId() {
    return resultId;
  }

  public void setQuery(String query) {
    this.query.set(query);
    if (pendingSearch != null) {
      pendingSearch.cancel(false);
    }
    pendingSearch =
        debounceExecutor.schedule(this::search, 300, java.util.concurrent.TimeUnit.MILLISECONDS);
  }

  public void selectResult(String resultId) {
    this.resultId = resultId;
  }

  public void addIngredientFilter(String ingredient) {
    ingredients.add(ingredient);
    search();
  }

  public void removeIngredientFilter(String ingredient) {
    for (int i = 0; i < ingredients.size(); i++) {
      if (ingredients.get(i).toLowerCase(Locale.ROOT).equals(ingredient.toLowerCase(Locale.ROOT))) {
        ingredients.remove(i);
        break;
      }
    }
    search();
  }

  public void clearFilters() {
    ingredients.clear();
    query.set("");
    search();
  }

  public void selectPreviousResult() {
    if (resultId == null) {
      if (results.isEmpty()) {
        return;
      } else {
        resultId = results.get(0).getId();
        return;
      }
    } else if (results.isEmpty()) {
      return;
    } else if (results.getFirst().getId().equals(resultId)) {
      return;
    } else {
      for (int i = 1; i < results.size(); i++) {
        if (results.get(i).getId().equals(resultId)) {
          resultId = results.get(i - 1).getId();
          break;
        }
      }
    }
  }

  public void selectNextResult() {
    if (resultId == null) {
      if (results.isEmpty()) {
        return;
      } else {
        resultId = results.get(0).getId();
        return;
      }
    } else if (results.isEmpty()) {
      return;
    } else if (resultId.equals(results.get(results.size() - 1).getId())) {
      return;
    } else {
      for (int i = 0; i < results.size(); i++) {
        if (results.get(i).getId().equals(resultId)) {
          resultId = results.get(i + 1).getId();
          break;
        }
      }
    }
  }

  public void navigateToSelectedResult() {
    if (resultId == null) {
      return;
    } else {
      navi.navigateToRecipe(resultId);
    }
  }

  public void search() {
    searching.set(true);
    status.set("Searching...");

    BackgroundTaskRunner.run(
        () -> {
          ArrayList<Recipe> found = new ArrayList<>();
          if (query.get().isEmpty()) {
            found.addAll(libr.listAllRecipes());
          } else {
            found.addAll(libr.resolveRecipes(query.get()));
          }

          ArrayList<Recipe> hasBoth = new ArrayList<>();
          if (!ingredients.isEmpty()) {
            for (int i = found.size() - 1; i >= 0; i--) {
              int foundR = 0;
              for (String ingredient : ingredients) {
                String ingName = ingredient.toLowerCase(Locale.ROOT);
                for (Ingredient ing : found.get(i).getIngredients()) {
                  if (ing.getName().toLowerCase(Locale.ROOT).equals(ingName)) {
                    foundR++;
                    break;
                  }
                }
              }
              if (foundR == ingredients.size()) {
                hasBoth.add(found.get(i));
              }
            }
            return hasBoth;
          }
          return found;
        },
        foundRecipes -> {
          results.setAll(foundRecipes);
          searching.set(false);
          status.set(results.size() + " results");
        },
        error -> {
          searching.set(false);
          status.set("Error: " + error.getMessage());
        });
  }
}
