package com.jediterm.terminal.model.hyperlinks;

import com.jediterm.core.compatibility.Java8;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * @author traff
 */
public class LinkResult {
  private final List<LinkResultItem> myItemList;

  public LinkResult(@NotNull LinkResultItem item) {
    this(Java8.listOf(item));
  }

  public LinkResult(@NotNull List<LinkResultItem> itemList) {
    myItemList = itemList;
  }

  public List<LinkResultItem> getItems() {
    return myItemList;
  }
}
