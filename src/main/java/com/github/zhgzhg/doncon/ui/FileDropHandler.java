package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.Shell;

import javax.swing.TransferHandler;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Types the paths of the files dropped on the terminal, which the IDE would otherwise add to the sketch.
 */
final class FileDropHandler extends TransferHandler {
    private final Shell shell;
    private final Consumer<String> terminal;

    FileDropHandler(final Shell shell, final Consumer<String> terminal) {
        this.shell = shell;
        this.terminal = terminal;
    }

    @Override
    public boolean canImport(final TransferSupport support) {
        if (support.isDrop()) {
            // by default it's moving, after which the IDE's editor deletes the dragged code
            if ((support.getSourceDropActions() & COPY) == 0) return false;
            support.setDropAction(COPY);
        }
        return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                || support.isDataFlavorSupported(DataFlavor.stringFlavor);
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean importData(final TransferSupport support) {
        try {
            if (support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                this.terminal.accept(paths(this.shell, (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor)));
            } else {
                this.terminal.accept((String) support.getTransferable().getTransferData(DataFlavor.stringFlavor));
            }
            return true;
        } catch (UnsupportedFlavorException | IOException e) {
            return false;
        }
    }

    static String paths(final Shell shell, final List<File> files) {
        return files.stream().map(File::getPath).map(shell::argument).collect(Collectors.joining(" "));
    }
}
