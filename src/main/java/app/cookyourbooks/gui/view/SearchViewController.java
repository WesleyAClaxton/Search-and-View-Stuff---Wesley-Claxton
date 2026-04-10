package app.cookyourbooks.gui.view;

import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;

import app.cookyourbooks.gui.viewmodel.SearchViewModel;
import app.cookyourbooks.model.Recipe;

@SuppressWarnings(
    "NullAway") // added because it threw a fit over my FXML variables (below) not being initialized
// in the constructor.
public class SearchViewController {

  @FXML private TextField searchField;
  @FXML private ProgressIndicator searchProgress;
  @FXML private TextField searchTags;
  @FXML private FlowPane ingredientTags;
  @FXML private Label searchStatus;
  @FXML private ListView<Recipe> searchResults;
  @FXML private Button clearFiltersButton;

  private final SearchViewModel vm;

  public SearchViewController(SearchViewModel m) {
    this.vm = m;
  }

  @FXML
  private void initialize() {
    searchField.textProperty().bindBidirectional(vm.queryProperty());
    searchField.textProperty().addListener((obs, old, newVal) -> vm.setQuery(newVal));
    searchProgress.visibleProperty().bind(vm.searchingProperty());
    searchStatus.textProperty().bind(vm.statusMessageProperty());
    searchResults.setItems(vm.resultsProperty());
    searchResults.setCellFactory(
        lv ->
            new ListCell<Recipe>() {
              @Override
              protected void updateItem(Recipe recipe, boolean empty) {
                super.updateItem(recipe, empty);
                setText(empty || recipe == null ? null : recipe.getTitle());
              }
            });
    searchTags.setOnAction(
        e -> {
          String tag = searchTags.getText().trim();
          if (!tag.isEmpty() && !vm.ingredientFiltersProperty().contains(tag)) {
            vm.addIngredientFilter(tag);
            searchTags.clear();
          }
        });
    vm.ingredientFiltersProperty()
        .addListener(
            (ListChangeListener<String>)
                c -> {
                  ingredientTags.getChildren().clear();
                  for (String ingredient : vm.ingredientFiltersProperty()) {
                    Button tagButton = new Button(ingredient);
                    tagButton.setStyle(
                        "-fx-background-color: lightgray; -fx-padding: 5px; -fx-border-radius: 5px;");
                    tagButton.setOnAction(e -> vm.removeIngredientFilter(ingredient));
                    ingredientTags.getChildren().add(tagButton);
                  }
                });

    searchResults.setOnMouseClicked(
        e -> {
          Recipe selected = searchResults.getSelectionModel().getSelectedItem();
          if (selected != null) {
            vm.selectResult(selected.getId());
            vm.navigateToSelectedResult();
          }
        });

    searchResults.setOnKeyPressed(
        e -> {
          if (e.getCode() == KeyCode.ENTER) {
            vm.navigateToSelectedResult();
          } else if (e.getCode() == KeyCode.UP) {
            vm.selectPreviousResult();
          } else if (e.getCode() == KeyCode.DOWN) {
            vm.selectNextResult();
          }
        });

    clearFiltersButton.setOnAction(e -> vm.clearFilters());
  }
}
