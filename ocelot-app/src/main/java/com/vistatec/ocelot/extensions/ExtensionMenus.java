package com.vistatec.ocelot.extensions;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import com.vistatec.ocelot.plugin.api.ActionProvider;
import com.vistatec.ocelot.plugin.api.DocumentSink;
import com.vistatec.ocelot.plugin.api.DocumentSource;
import com.vistatec.ocelot.plugin.api.PluginAction;
import com.vistatec.ocelot.plugin.api.SegmentActionProvider;
import com.vistatec.ocelot.segment.model.OcelotSegment;

/**
 * Menus filled from plugins. They are rebuilt each time they open, so plugins
 * enabled or disabled in the Plugin Manager show up at once, and
 * {@code isReady()} / action states are current.
 */
public final class ExtensionMenus {
	private ExtensionMenus() {
	}

	/** How the main window saves a copy of the open document for Save To. */
	public interface CopyWriter {
		/**
		 * Saves a copy to a new temporary file. Returns empty if the user
		 * cancelled, or saving failed and the user has been told.
		 */
		Optional<Path> writeCopy();
	}

	private static void onOpen(JMenu menu, Runnable rebuild) {
		menu.addMenuListener(new MenuListener() {
			@Override
			public void menuSelected(MenuEvent e) {
				rebuild.run();
			}

			@Override
			public void menuDeselected(MenuEvent e) {
			}

			@Override
			public void menuCanceled(MenuEvent e) {
			}
		});
	}

	/** File &gt; Open From. */
	public static JMenu openFrom(ExtensionHost host, Consumer<Path> opener) {
		JMenu menu = new JMenu("Open From");
		onOpen(menu, () -> {
			menu.removeAll();
			for (ExtensionHost.Named<DocumentSource> s : host.sources()) {
				JMenuItem item = new JMenuItem(s.label());
				item.setEnabled(host.isReady(s));
				item.addActionListener(e -> host.open(s, opener));
				menu.add(item);
			}
			addNoneItem(menu);
		});
		return menu;
	}

	/** File &gt; Save To. Entries are disabled while {@code canSave} is false. */
	public static JMenu saveTo(ExtensionHost host, BooleanSupplier canSave, CopyWriter copyWriter) {
		JMenu menu = new JMenu("Save To");
		onOpen(menu, () -> {
			menu.removeAll();
			boolean documentOpen = canSave.getAsBoolean();
			for (ExtensionHost.Named<DocumentSink> s : host.sinks()) {
				JMenuItem item = new JMenuItem(s.label());
				item.setEnabled(documentOpen && host.isReady(s));
				item.addActionListener(e -> copyWriter.writeCopy().ifPresent(copy -> host.documentInfo()
						.ifPresent(info -> host.save(s, copy, info))));
				menu.add(item);
			}
			addNoneItem(menu);
		});
		return menu;
	}

	private static void addNoneItem(JMenu menu) {
		if (menu.getItemCount() == 0) {
			JMenuItem none = new JMenuItem("No plugins installed");
			none.setEnabled(false);
			menu.add(none);
		}
	}

	/**
	 * Adds plugin actions to {@code menu} each time it opens, after its first
	 * {@code fixedItems} items: one submenu per action provider.
	 */
	public static void addActions(ExtensionHost host, JMenu menu, int fixedItems) {
		onOpen(menu, () -> {
			while (menu.getMenuComponentCount() > fixedItems) {
				menu.remove(menu.getMenuComponentCount() - 1);
			}
			List<ExtensionHost.Named<ActionProvider>> providers = host.actionProviders();
			boolean separated = false;
			for (ExtensionHost.Named<ActionProvider> p : providers) {
				List<PluginAction> actions = host.actions(p);
				if (actions.isEmpty()) {
					continue;
				}
				if (!separated) {
					menu.addSeparator();
					separated = true;
				}
				JMenu sub = new JMenu(p.label());
				for (PluginAction a : actions) {
					sub.add(item(host, p, a));
				}
				menu.add(sub);
			}
		});
	}

	/** Items for a segment's context menu. */
	public static List<JMenuItem> segmentItems(ExtensionHost host, OcelotSegment segment, boolean target) {
		List<Map.Entry<ExtensionHost.Named<SegmentActionProvider>, PluginAction>> actions = host
				.segmentActions(segment, target);
		return actions.stream().map(e -> item(host, e.getKey(), e.getValue()))
				.collect(java.util.stream.Collectors.toList());
	}

	private static JMenuItem item(ExtensionHost host, ExtensionHost.Named<?> owner, PluginAction action) {
		JMenuItem item = new JMenuItem(action.label());
		item.setEnabled(host.isEnabled(owner, action));
		item.addActionListener(e -> host.run(owner, action));
		return item;
	}
}
