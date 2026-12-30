package com.vistatec.ocelot.tm;

import java.util.concurrent.CancellationException;

/**
 * Hears how an import into a TM is going, and can stop it. Called on the
 * thread doing the import.
 */
public interface TmImportProgress {

	/** Reports how many translation units have been indexed so far. */
	void unitsIndexed(int count);

	/**
	 * Whether to stop. The import then throws a {@link CancellationException},
	 * and the half-made TM is removed.
	 */
	boolean isCancelled();

	/** No reports, and never cancelled. */
	TmImportProgress NONE = new TmImportProgress() {
		@Override
		public void unitsIndexed(int count) {
		}

		@Override
		public boolean isCancelled() {
			return false;
		}
	};
}
