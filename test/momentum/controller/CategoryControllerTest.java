package momentum.controller;

import static momentum.controller.ControllerTestSupport.CLOCK;
import static momentum.controller.ControllerTestSupport.TODAY;
import static momentum.controller.ControllerTestSupport.form;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.ValidationException;

class CategoryControllerTest {

    @TempDir
    Path dataDir;

    private Workspace ws;
    private CategoryController categories;
    private ActivityController activities;

    @BeforeEach
    void setUp() {
        ws = ControllerTestSupport.workspace("bob");
        FileHandler files = new FileHandler(dataDir);
        categories = new CategoryController(ws, files);
        activities = new ActivityController(ws, files, CLOCK);
    }

    @Test
    @DisplayName("TC-CAT-01 Duplicate names are rejected ignoring case and extra spaces")
    @TestSpec(input = "'  aCaDeMiCs ' and 'Fitness'",
            expected = "\"A category with this name already exists.\" both times")
    void duplicates() {
        ValidationException e = assertThrows(ValidationException.class, () -> categories.addCategory("  aCaDeMiCs "));
        assertEquals("A category with this name already exists.", e.getMessage());
        assertThrows(ValidationException.class, () -> categories.addCategory("Fitness"));
    }

    @Test
    @DisplayName("TC-CAT-02 A new category is added and its normalised name joins the HashSet")
    @TestSpec(input = "'  Creative    Work '",
            expected = "Saved as 'Creative Work'; HashSet contains 'creative work'")
    void add() throws IOException {
        Category c = categories.addCategory("  Creative    Work ");
        assertEquals("Creative Work", c.getName());
        assertTrue(ws.getCategoryNameSet().contains("creative work"));
    }

    @Test
    @DisplayName("TC-CAT-03 Rename: changing only the letter case is allowed; taking another name is not")
    @TestSpec(input = "Rename Academics to 'ACADEMICS', 'fitness', then 'Study'",
            expected = "Case change allowed; 'fitness' refused; 'study' replaces 'academics' in the set")
    void rename() throws IOException {
        Category academics = ws.getCategories().get(0);
        categories.renameCategory(academics.getId(), "ACADEMICS");
        assertEquals("ACADEMICS", academics.getName());
        assertThrows(ValidationException.class, () -> categories.renameCategory(academics.getId(), "fitness"));
        categories.renameCategory(academics.getId(), "Study");
        assertTrue(ws.isCategoryNameTaken("study"));
        assertTrue(!ws.isCategoryNameTaken("academics"));
    }

    @Test
    @DisplayName("TC-CAT-04 A category used by activities cannot be deleted")
    @TestSpec(input = "Delete Fitness while one activity uses it",
            expected = "Refused: 'used by 1 activity'")
    void deleteInUse() throws IOException {
        Category fitness = ws.getCategories().get(1);
        activities.createActivity(form("Run", fitness.getId(), TODAY, 20, ActivityStatus.COMPLETED));
        ValidationException e = assertThrows(ValidationException.class, () -> categories.deleteCategory(fitness.getId()));
        assertTrue(e.getMessage().contains("used by 1 activity"));
        assertEquals(1, categories.countActivities(fitness.getId()));
    }

    @Test
    @DisplayName("TC-CAT-05 Move-and-delete reassigns activities, then removes the category")
    @TestSpec(input = "Move Fitness's activities to Academics and delete Fitness",
            expected = "1 activity moved; Fitness removed from the list and the set")
    void moveAndDelete() throws IOException {
        Category academics = ws.getCategories().get(0);
        Category fitness = ws.getCategories().get(1);
        Activity run = activities.createActivity(form("Run", fitness.getId(), TODAY, 20, ActivityStatus.COMPLETED));
        assertEquals(1, categories.moveActivitiesAndDelete(fitness.getId(), academics.getId()));
        assertNull(ws.findCategory(fitness.getId()));
        assertEquals(academics.getId(), ws.findActivity(run.getId()).getCategoryId());
        assertTrue(!ws.isCategoryNameTaken("fitness"));
    }

    @Test
    @DisplayName("TC-CAT-06 An unused category can be deleted")
    @TestSpec(input = "Delete the unused Fitness category",
            expected = "1 category left")
    void deleteUnused() throws IOException {
        Category fitness = ws.getCategories().get(1);
        categories.deleteCategory(fitness.getId());
        assertEquals(1, ws.getCategories().size());
    }
}
