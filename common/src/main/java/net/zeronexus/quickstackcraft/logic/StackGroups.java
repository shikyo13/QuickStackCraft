package net.zeronexus.quickstackcraft.logic;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Counts exact stack variants in encounter order, preserving inventory and storage priority. */
public final class StackGroups {
    private final List<Entry> entries = new ArrayList<>();
    private final Map<Item, Entry> variants = new IdentityHashMap<>();

    public void add(ItemStack stack) {
        if (stack.isEmpty()) return;
        Entry first = variants.get(stack.getItem());
        for (Entry entry = first; entry != null; entry = entry.next) {
            if (ItemStack.isSameItemSameComponents(entry.stack, stack)) {
                entry.count = (int) Math.min(Integer.MAX_VALUE, (long) entry.count + stack.getCount());
                return;
            }
        }
        Entry entry = new Entry(stack, first);
        entries.add(entry);
        variants.put(stack.getItem(), entry);
    }

    public int size() {
        return entries.size();
    }

    public ItemStack stack(int index) {
        return entries.get(index).stack;
    }

    public int count(int index) {
        return entries.get(index).count;
    }

    private static final class Entry {
        final ItemStack stack;
        final Entry next;
        int count;

        Entry(ItemStack source, Entry next) {
            this.stack = source.copyWithCount(1);
            this.count = source.getCount();
            this.next = next;
        }
    }
}
