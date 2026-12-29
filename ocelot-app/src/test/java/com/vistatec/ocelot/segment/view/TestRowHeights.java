package com.vistatec.ocelot.segment.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.LqiJsonConfigService;
import com.vistatec.ocelot.config.LqiJsonConfigTransferService;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.rules.RuleConfiguration;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SimpleSegment;
import com.vistatec.ocelot.segment.model.okapi.TextContainerVariant;
import com.vistatec.ocelot.services.SegmentServiceImpl;
import com.vistatec.ocelot.xliff.XLIFFDocument;

import net.sf.okapi.common.resource.TextContainer;

/**
 * Row heights in a long document: only the rows in view are measured at
 * first, the rest are measured in the background, and in the end every row is
 * as tall as measuring it gives, without what's in view moving.
 */
public class TestRowHeights {
	private static final int ROWS = 2000;
	private static final int LONG_ROW = 0;
	private static final int SHORT_ROW = 1;
	private JFrame frame;
	private SegmentView view;
	private SegmentView.SegmentViewTable table;

	@Before
	public void setUp() throws Exception {
		assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		List<OcelotSegment> segments = new ArrayList<>();
		String words = "Lorem ipsum dolor sit amet consectetur adipiscing elit sed do eiusmod tempor ";
		for (int i = 0; i < ROWS; i++) {
			// From one word to several lines.
			String text = words.repeat(1 + i % 7).substring(0, 6 + (i * 37) % (words.length() * (1 + i % 7) - 6));
			if (i == LONG_ROW) {
				text = words.repeat(40); // Many more than 10 lines.
			}
			// Okapi variants, which (unlike the simple ones) can be edited.
			segments.add(new SimpleSegment(i + 1, new TextContainerVariant(new TextContainer(text)),
					new TextContainerVariant(new TextContainer(text.toUpperCase())),
					new TextContainerVariant(new TextContainer("")), null));
		}
		// Only its segments are needed (and a JMock mock can't be called from the event thread).
		XLIFFDocument xliff = (XLIFFDocument) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] { XLIFFDocument.class }, (proxy, method, args) -> {
					if (method.getName().equals("getSegments")) {
						return segments;
					}
					throw new UnsupportedOperationException(method.getName());
				});
		OcelotEventQueue events = new EventBusWrapper(new EventBus());
		SegmentServiceImpl service = new SegmentServiceImpl(events);
		service.setSegments(xliff);
		OcelotJsonConfigService config = new OcelotJsonConfigService(new OcelotJsonConfigTransferService(
				new File(getClass().getResource("col_config.json").toURI())));
		LqiJsonConfigService lqi = new LqiJsonConfigService(new LqiJsonConfigTransferService(
				new File(getClass().getResource("/com/vistatec/ocelot/config/lqi_config.json").toURI())));
		RuleConfiguration rules = new RuleConfiguration();
		onEdt(() -> {
			view = new SegmentView(events, new SegmentTableModel(service, rules, config), rules, null, lqi);
			table = (SegmentView.SegmentViewTable) view.getTable();
			frame = new JFrame();
			frame.add(view);
			// Displayable, so it lays out, but not shown.
			frame.addNotify();
			frame.setSize(1000, 700);
			view.reloadTable();
			frame.validate();
			return null;
		});
	}

	@After
	public void tearDown() throws Exception {
		if (frame != null) {
			onEdt(() -> { frame.dispose(); return null; });
		}
	}

	@Test
	public void rowsInViewAreMeasuredFirstAndTheRestInTheBackground() throws Exception {
		int measuredAtFirst = onEdt(() -> table.measuredRowCount());
		assertTrue("measured " + measuredAtFirst + " rows at first", measuredAtFirst > 0 && measuredAtFirst < 50);
		assertEquals(0, onEdt(this::visibleRowsNotExact).intValue());

		// Scrolled to the middle before the background pass gets there.
		onEdt(() -> { table.scrollRectToVisible(table.getCellRect(ROWS / 2, 0, true)); return null; });
		assertEquals(0, onEdt(this::visibleRowsNotExact).intValue());
		String inView = onEdt(this::topOfView);

		long deadline = System.currentTimeMillis() + 60_000;
		while (!onEdt(table::allRowsMeasured)) {
			assertTrue("background pass didn't finish", System.currentTimeMillis() < deadline);
			Thread.sleep(50);
		}
		assertEquals(ROWS, onEdt(() -> table.measuredRowCount()).intValue());
		assertEquals("the view moved", inView, onEdt(this::topOfView));
		assertEquals(0, onEdt(() -> rowsNotExact(0, ROWS - 1)).intValue());
	}

	@Test
	public void resizingEstimatesAgainAndMeasuresTheRowsInView() throws Exception {
		onEdt(() -> { frame.setSize(700, 700); frame.validate(); return null; });
		int measured = onEdt(() -> table.measuredRowCount());
		assertTrue("measured " + measured + " rows after resizing", measured > 0 && measured < 50);
		assertEquals(0, onEdt(this::visibleRowsNotExact).intValue());
	}

	@Test
	public void editingALongSegmentDoesNotShrinkIt() throws Exception {
		int before = onEdt(() -> table.getRowHeight(LONG_ROW));
		int editing = heightWhileEditing(LONG_ROW);
		assertTrue("was " + before + " px, " + editing + " px while editing", editing > before);
	}

	@Test
	public void editingAShortSegmentGivesItRoomToEdit() throws Exception {
		int before = onEdt(() -> table.getRowHeight(SHORT_ROW));
		int editing = heightWhileEditing(SHORT_ROW);
		int lines = onEdt(() -> table.getFontMetrics(table.getFont()).getHeight());
		assertTrue("was " + before + " px, " + editing + " px while editing", editing >= 10 * lines && editing > before);
	}

	/** Starts editing the row's target with a double click, as a person does. */
	private int heightWhileEditing(int row) throws Exception {
		return onEdt(() -> {
			int col = view.getTableModel().getSegmentTargetColumnIndex();
			table.setRowSelectionInterval(row, row);
			Rectangle cell = table.getCellRect(row, col, true);
			assertTrue(table.editCellAt(row, col, new MouseEvent(table, MouseEvent.MOUSE_PRESSED,
					System.currentTimeMillis(), 0, cell.x + 10, cell.y + 5, 2, false, MouseEvent.BUTTON1)));
			table.doLayout();
			int height = table.getRowHeight(row);
			table.getCellEditor().cancelCellEditing();
			return height;
		});
	}

	/** The top row in view, and how far its top is above the view's. */
	private String topOfView() {
		Rectangle visible = table.getVisibleRect();
		int row = table.rowAtPoint(new Point(0, visible.y));
		return row + " at " + (visible.y - table.getCellRect(row, 0, true).y);
	}

	private int visibleRowsNotExact() {
		Rectangle visible = table.getVisibleRect();
		int first = table.rowAtPoint(new Point(0, visible.y));
		int last = table.rowAtPoint(new Point(0, visible.y + visible.height - 1));
		return rowsNotExact(first, last < 0 ? table.getRowCount() - 1 : last);
	}

	/** How many rows aren't as tall as measuring them gives. Leaves them as they were. */
	private int rowsNotExact(int first, int last) {
		int wrong = 0;
		for (int row = first; row <= last; row++) {
			int height = table.getRowHeight(row);
			view.updateRowHeight(row, table.getRowMargin());
			if (table.getRowHeight(row) != height) {
				wrong++;
				table.setRowHeight(row, height);
			}
		}
		return wrong;
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		Object[] result = new Object[1];
		Exception[] failure = new Exception[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				result[0] = task.call();
			} catch (Exception e) {
				failure[0] = e;
			}
		});
		if (failure[0] != null) {
			throw failure[0];
		}
		@SuppressWarnings("unchecked")
		T t = (T) result[0];
		return t;
	}
}
