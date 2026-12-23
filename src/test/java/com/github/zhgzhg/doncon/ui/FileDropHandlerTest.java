package com.github.zhgzhg.doncon.ui;

import com.github.zhgzhg.doncon.terminal.Shell;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.peer.DropTargetContextPeer;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class FileDropHandlerTest {
    private final List<String> calls = new ArrayList<>();
    private String received;

    @Test
    void copiesTheDraggedCodeInsteadOfMovingIt() {
        drop("void loop() {}", DnDConstants.ACTION_MOVE, DnDConstants.ACTION_COPY_OR_MOVE);
        assertEquals("void loop() {}", this.received);
        assertEquals(Arrays.asList("acceptDrag[" + DnDConstants.ACTION_COPY + "]", "acceptDrop[" + DnDConstants.ACTION_COPY + "]",
                "dropComplete[true]"), this.calls);
    }

    @Test
    void refusesWhatCanOnlyBeMoved() {
        drop("void loop() {}", DnDConstants.ACTION_MOVE, DnDConstants.ACTION_MOVE);
        assertNull(this.received);
        assertEquals(Arrays.asList("rejectDrag[]", "rejectDrop[]"), this.calls);
    }

    /**
     * The same way as when the user does it, except for the part done by the operating system.
     */
    private void drop(final String text, final int action, final int sourceActions) {
        assumeFalse(GraphicsEnvironment.isHeadless());
        JPanel panel = new JPanel();
        panel.setTransferHandler(new FileDropHandler(new Shell("bash", "bash"), dropped -> this.received = dropped));
        DropTarget target = panel.getDropTarget();
        StringSelection code = new StringSelection(text);
        target.getDropTargetContext().addNotify((DropTargetContextPeer) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] { DropTargetContextPeer.class }, (proxy, method, arguments) -> {
                    switch (method.getName()) {
                        case "getTransferDataFlavors":
                            return new DataFlavor[] { DataFlavor.stringFlavor };
                        case "getTransferable":
                            return code;
                        case "isTransferableJVMLocal":
                            return true;
                        case "getTargetActions":
                            return sourceActions;
                        default:
                            this.calls.add(method.getName() + (arguments != null ? Arrays.toString(arguments) : "[]"));
                            return null;
                    }
                }));
        target.dragEnter(new DropTargetDragEvent(target.getDropTargetContext(), new Point(), action, sourceActions));
        target.drop(new DropTargetDropEvent(target.getDropTargetContext(), new Point(), action, sourceActions));
    }
}
