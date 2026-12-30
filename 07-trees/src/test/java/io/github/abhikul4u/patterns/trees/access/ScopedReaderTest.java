package io.github.abhikul4u.patterns.trees.access;

import io.github.abhikul4u.patterns.trees.SampleTrees;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScopedReaderTest {

    private final TreeIndex index = TreeIndex.of(SampleTrees.chain());
    private final ScopedReader reader = new ScopedReader(index);
    private final Scope westManager = new Scope("west.manager", Set.of("R-W"));

    @Test
    void aGrantOnARegionCoversEverythingUnderIt() {
        assertThat(reader.find(westManager, "T-3").id()).isEqualTo("T-3");
        assertThat(reader.find(westManager, "R-W").id()).isEqualTo("R-W");
    }

    @Test
    void aSiblingRegionAndAMissingIdLookTheSame() {
        assertThatThrownBy(() -> reader.find(westManager, "T-4"))
                .isInstanceOf(AccessDeniedException.class).hasMessage("no access to node T-4");
        assertThatThrownBy(() -> reader.find(westManager, "T-404"))
                .isInstanceOf(AccessDeniedException.class).hasMessage("no access to node T-404");
    }

    @Test
    void theParentIsNotVisibleJustBecauseAChildIs() {
        assertThatThrownBy(() -> reader.find(westManager, "E-1")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void theBreadcrumbStartsWhereTheCallersViewStarts() {
        assertThat(reader.breadcrumb(westManager, "T-2")).containsExactly("R-W", "S-PUN-1", "T-2");
        assertThat(reader.breadcrumb(new Scope("finance", Set.of("E-1")), "T-2"))
                .containsExactly("E-1", "R-W", "S-PUN-1", "T-2");
    }

    @Test
    void aGrantOnAnIdThatDoesNotExistCoversNothing() {
        Scope odd = new Scope("odd", Set.of("T-404"));
        assertThat(odd.covers(index, "T-404")).isFalse();
        assertThatThrownBy(() -> reader.find(odd, "T-404")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void theIndexAnswersUpwardQuestions() {
        assertThat(index.parentOf("S-MUM-1")).contains("R-W");
        assertThat(index.depthOf("T-1")).isEqualTo(4);
        assertThat(index.isWithin("T-1", "R-S")).isFalse();
        assertThat(index.size()).isEqualTo(10);
    }
}
