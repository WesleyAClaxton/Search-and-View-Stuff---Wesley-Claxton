package app.cookyourbooks.gui.viewmodel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;

import javafx.application.Platform;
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

  // returns the searching property
  @Override
  public BooleanProperty searchingProperty() {
    return searching;
  }
 
  // returns the status message
  @Override
  public StringProperty statusMessageProperty() {
    return status;
  }

  // returns the filters property
  @Override
  public ObservableList<String> ingredientFiltersProperty() {
    return ingredients;
  }

  // returns the results
  @Override
  public ObservableList<Recipe> resultsProperty() {
    return results;
  }

  // returns the query
  @Override
  public StringProperty queryProperty() {
    return query;
  }

  // returns the filters
  @Override
  public List<String> getIngredientFilters() {
    return ingredients;
  }

  // returns the ids of the results
  @Override
  public List<String> getResultIds() {
    return results.stream().map(Recipe::getId).toList();
  }

  // returns the query
  @Override
  public String getQuery() {
    return query.get();
  }

  // returns if it is searching or not
  @Override
  public boolean isSearching() {
    return searching.get();
  }

  // returns the status message
  @Override
  public String getStatusMessage() {
    return status.get();
  }

  // returns the selected result id
  @Override
  public @Nullable String getSelectedResultId() {
    return resultId;
  }

  /* 
   * Sets the query and initiates a search after a delay.
   * If the message is committed again before the delay expires, the previous pending search is cancelled and rescheduled.
   * For instance, if 150 ms has passed after the last keystroke, but then another happens, it sets the timer back to 0.
   */
  @Override
  public void setQuery(String query) {
    this.query.set(query);
    if (pendingSearch != null) {
      pendingSearch.cancel(false);
    }
    pendingSearch =
        debounceExecutor.schedule(
            () -> Platform.runLater(this::search), 300, java.util.concurrent.TimeUnit.MILLISECONDS);
  }

  // selects the result, sets the resultId to that id.
  @Override
  public void selectResult(String resultId) {
    this.resultId = resultId;
  }

  // adds a specified ingredient filter, but checks if it's already there, preventing duplicates. Searches after to show the new results.
  @Override
  public void addIngredientFilter(String ingredient) {
    for (int i = 0; i < ingredients.size(); i++) {
      if (ingredient.toLowerCase(Locale.ROOT).equals(ingredients.get(i).toLowerCase(Locale.ROOT))) {
        return;
      }
    }
    ingredients.add(ingredient);
    search();
  }

  // removes a specified ingredient filter. Searches after to show the new results.
  @Override
  public void removeIngredientFilter(String ingredient) {
    for (int i = 0; i < ingredients.size(); i++) {
      if (ingredients.get(i).toLowerCase(Locale.ROOT).equals(ingredient.toLowerCase(Locale.ROOT))) {
        ingredients.remove(i);
        break;
      }
    }
    search();
  }

  // clears all ingredient filters and the search query. Searches after to show the new results.
  @Override
  public void clearFilters() {
    ingredients.clear();
    query.set("");
    search();
  }

  // Selects the previous result in the list. If at the top of the list, it does nothing.
  @Override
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

  // selects the next result in the list. If at the bottom of the list, it does nothing.
  @Override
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

  // uses navigationService to look through and get to the result selected.
  @Override
  public void navigateToSelectedResult() {
    if (resultId == null) {
      return;
    } else {
      navi.navigateToRecipe(resultId);
    }
  }

  /* 
   * Performs a search based on the current query and ingredient filters.
   * The search is performed via a background task runner, and updates the results, searching status, and status message accordingly.
   * The search logic is as follows:
   * If the query is empty, it retrieves all recipes from the librarian. Otherwise, it resolves recipes matching the query.
   * If there are active ingredient filters, it further filters the results to only include recipes that contain all specified ingredients (case-insensitive match).
   * Finally, it updates the results list and status message on the JavaFX Application Thread.
   * If an error occurs during the search, it updates the status message to indicate the error.
   */
  @Override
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
