package com.vistatec.ocelot.extensions;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

/**
 * Runs plugins' slow work on daemon threads, and shows what is running in a
 * small toolbar indicator.
 */
class BackgroundTasks {
	private final ExecutorService executor;
	private final List<String> running = new ArrayList<>();
	private JPanel widget;
	private JLabel label;

	BackgroundTasks() {
		AtomicInteger n = new AtomicInteger();
		executor = Executors.newCachedThreadPool(r -> {
			Thread t = new Thread(r, "ocelot-plugin-task-" + n.incrementAndGet());
			t.setDaemon(true);
			return t;
		});
	}

	<T> CompletableFuture<T> submit(String description, Callable<T> task) {
		CompletableFuture<T> future = new CompletableFuture<>();
		started(description);
		executor.execute(() -> {
			try {
				future.complete(task.call());
			} catch (Throwable t) {
				future.completeExceptionally(t);
			} finally {
				finished(description);
			}
		});
		return future;
	}

	private synchronized void started(String description) {
		running.add(description);
		refresh();
	}

	private synchronized void finished(String description) {
		running.remove(description);
		refresh();
	}

	synchronized int runningCount() {
		return running.size();
	}

	private void refresh() {
		String text;
		synchronized (this) {
			text = running.isEmpty() ? null
					: running.get(0) + (running.size() > 1 ? " (+" + (running.size() - 1) + " more)" : "");
		}
		SwingUtilities.invokeLater(() -> {
			if (widget != null) {
				widget.setVisible(text != null);
				label.setText(text == null ? "" : text + "\u2026");
			}
		});
	}

	/** The toolbar indicator. Call on the event thread. */
	JComponent widget() {
		if (widget == null) {
			widget = new JPanel();
			widget.setOpaque(false);
			widget.setLayout(new BoxLayout(widget, BoxLayout.X_AXIS));
			JProgressBar bar = new JProgressBar();
			bar.setIndeterminate(true);
			bar.setPreferredSize(new Dimension(60, 12));
			bar.setMaximumSize(new Dimension(60, 12));
			label = new JLabel();
			widget.add(bar);
			widget.add(javax.swing.Box.createHorizontalStrut(5));
			widget.add(label);
			widget.setVisible(false);
			refresh();
		}
		return widget;
	}

	void shutdown() {
		executor.shutdown();
		try {
			executor.awaitTermination(2, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
