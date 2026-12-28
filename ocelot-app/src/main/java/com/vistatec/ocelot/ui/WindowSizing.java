package com.vistatec.ocelot.ui;

import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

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

	/**
	 * Fits saved window bounds to the screens there are now, which may not be
	 * the ones they were saved on (a monitor unplugged, a lower resolution).
	 * The window goes on the screen it overlaps most, made no larger than
	 * that screen and moved onto it; if it overlaps none, it's centered on the
	 * first (the primary).
	 *
	 * @param saved
	 *            the saved bounds
	 * @param screens
	 *            the usable area of each screen, the primary first
	 * @return where to put the window, or null if there are no screens
	 */
	public static Rectangle placeOnScreens(Rectangle saved, List<Rectangle> screens) {
		if (screens.isEmpty()) {
			return null;
		}
		Rectangle target = null;
		long overlap = 0;
		for (Rectangle screen : screens) {
			Rectangle common = screen.intersection(saved);
			long area = common.isEmpty() ? 0 : (long) common.width * common.height;
			if (area > overlap) {
				overlap = area;
				target = screen;
			}
		}
		boolean center = target == null;
		if (center) {
			target = screens.get(0);
		}
		int width = Math.min(saved.width, target.width);
		int height = Math.min(saved.height, target.height);
		int x = center ? target.x + (target.width - width) / 2 : clamp(saved.x, target.x, target.x + target.width - width);
		int y = center ? target.y + (target.height - height) / 2 : clamp(saved.y, target.y, target.y + target.height - height);
		return new Rectangle(x, y, width, height);
	}

	/** The usable area (without task bars) of each screen, the primary first. */
	public static List<Rectangle> usableScreenAreas() {
		List<Rectangle> areas = new ArrayList<>();
		if (GraphicsEnvironment.isHeadless()) {
			return areas;
		}
		GraphicsEnvironment env = GraphicsEnvironment.getLocalGraphicsEnvironment();
		GraphicsDevice primary = env.getDefaultScreenDevice();
		List<GraphicsDevice> devices = new ArrayList<>(List.of(env.getScreenDevices()));
		devices.remove(primary);
		devices.add(0, primary);
		for (GraphicsDevice device : devices) {
			GraphicsConfiguration gc = device.getDefaultConfiguration();
			Rectangle bounds = gc.getBounds();
			Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);
			areas.add(new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
					bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom));
		}
		return areas;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(value, max));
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
