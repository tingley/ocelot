package com.vistatec.ocelot.ui;

import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Sizes windows from their contents instead of fixed pixel sizes, which break
 * when fonts or window frames are larger than the ones they were chosen on
 * (on X11 under WSL, frames take 76 px of width and 97 of height).
 */
public final class WindowSizing {
	private WindowSizing() {
	}

	/**
	 * Sizes the window to its contents as they are now, and keeps it from
	 * being made smaller than that. It stays resizable: let a list or table
	 * take any extra room.
	 */
	public static void sizeToContents(Window window) {
		sizeToContents(window, 0, 0);
	}

	/**
	 * Sizes the window to its contents as they are now, but at least as large
	 * as given (frame included), for a window whose contents can start out
	 * empty. It can't be made smaller than that.
	 */
	public static void sizeToContents(Window window, int minWidth, int minHeight) {
		window.pack();
		enlarge(window, minWidth, minHeight);
		window.addWindowListener(new WindowAdapter() {
			@Override
			public void windowOpened(WindowEvent e) {
				// Only now is the window frame's size known on every platform:
				// on X11 the window is packed again once it is, which undoes
				// any size set before.
				enlarge(window, minWidth, minHeight);
				window.setMinimumSize(window.getSize());
			}
		});
	}

	private static void enlarge(Window window, int minWidth, int minHeight) {
		if (window.getWidth() < minWidth || window.getHeight() < minHeight) {
			window.setSize(Math.max(window.getWidth(), minWidth), Math.max(window.getHeight(), minHeight));
		}
	}

	/**
	 * Makes the window larger if its contents have grown (a longer message, a
	 * wider list of choices). Does nothing before it has been sized.
	 */
	public static void growToFit(Window window) {
		if (!window.isDisplayable()) {
			return;
		}
		Dimension wanted = window.getPreferredSize();
		if (wanted.width > window.getWidth() || wanted.height > window.getHeight()) {
			window.setSize(Math.max(wanted.width, window.getWidth()), Math.max(wanted.height, window.getHeight()));
		}
	}
}
