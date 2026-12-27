package com.vistatec.ocelot;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.List;

import javax.swing.JMenuItem;

import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.events.api.EventBusWrapper;

public class TestTextContextMenu {

    private static List<String> items(boolean target) {
        TextContextMenu menu = new TextContextMenu(new EventBusWrapper(new EventBus()), null, "text", 0, target, null);
        return Arrays.stream(menu.getComponents()).map(c -> ((JMenuItem) c).getText()).toList();
    }

    @Test
    public void sourceSelectionOffersConcordanceAndLinkedData() {
        assertEquals(List.of("Concordance Search", "Add Linked Data"), items(false));
    }

    @Test
    public void targetSelectionOffersLinkedDataOnly() {
        assertEquals(List.of("Add Linked Data"), items(true));
    }
}
