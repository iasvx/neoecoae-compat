package cn.lsnh.neoecocompat.workstation;

import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationModule;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Upgrade card inventory for Compact (fixed 1 slot) and Mega (dynamic installed + 1 auto-compacting slots).
 *
 * In dynamic mode:
 * - Slot count is always {@code installed.size() + 1}, exposing exactly one trailing empty slot.
 * - Duplicate module cards (same ECOWorkstationModules ID) are rejected.
 * - Removing a card from any index compacts subsequent cards left with no gaps.
 * - Deserializing legacy fixed-size (6-slot) ItemStackHandler NBT migrates all cards losslessly.
 */
public final class DynamicModuleInventory implements IItemHandlerModifiable {
    public static final ResourceLocation REGULAR_MODULE =
        ResourceLocation.fromNamespaceAndPath("neoecoae", "regular");

    private final boolean dynamic;
    private final Runnable onChanged;
    private final List<ItemStack> installed = new ArrayList<>();
    private Set<ResourceLocation> cachedModuleIds = Set.of(REGULAR_MODULE);
    private long revision;

    public DynamicModuleInventory(boolean dynamic, Runnable onChanged) {
        this.dynamic = dynamic;
        this.onChanged = onChanged;
    }

    public boolean isDynamic() {
        return dynamic;
    }

    public int getInstalledCount() {
        return installed.size();
    }

    public Set<ResourceLocation> getInstalledModuleIds() {
        return cachedModuleIds;
    }

    public long getRevision() {
        return revision;
    }

    @Override
    public int getSlots() {
        return dynamic ? installed.size() + 1 : 1;
    }

    @Override
    @NotNull
    public ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= installed.size()) {
            return ItemStack.EMPTY;
        }
        return installed.get(slot);
    }

    @Override
    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        if (slot < 0) {
            return;
        }
        if (stack.isEmpty()) {
            if (slot < installed.size()) {
                installed.remove(slot);
                rebuildCacheAndNotify();
            }
            return;
        }
        if (!LargeWorkstationModule.isUpgradeCard(stack)) {
            return;
        }
        ItemStack single = stack.copyWithCount(1);
        if (!dynamic) {
            if (slot != 0) return;
            if (installed.isEmpty()) {
                installed.add(single);
            } else {
                installed.set(0, single);
            }
            rebuildCacheAndNotify();
            return;
        }
        if (hasDuplicateModule(slot, single)) {
            return;
        }
        if (slot < installed.size()) {
            installed.set(slot, single);
        } else {
            installed.add(single);
        }
        rebuildCacheAndNotify();
    }

    @Override
    @NotNull
    public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isItemValid(slot, stack)) {
            return stack;
        }
        if (slot < installed.size()) {
            // Existing slot is already occupied (slot limit is 1).
            return stack;
        }
        if (!dynamic && !installed.isEmpty()) {
            return stack;
        }
        if (dynamic && slot != installed.size()) {
            return stack;
        }
        if (!simulate) {
            installed.add(stack.copyWithCount(1));
            rebuildCacheAndNotify();
        }
        return stack.getCount() <= 1 ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - 1);
    }

    @Override
    @NotNull
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0 || slot < 0 || slot >= installed.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack existing = installed.get(slot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack extracted = existing.copyWithCount(1);
        if (!simulate) {
            installed.remove(slot);
            rebuildCacheAndNotify();
        }
        return extracted;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        if (stack.isEmpty() || slot < 0 || slot >= getSlots()) {
            return false;
        }
        if (!LargeWorkstationModule.isUpgradeCard(stack)) {
            return false;
        }
        return !dynamic || !hasDuplicateModule(slot, stack);
    }

    public List<ItemStack> drainAll() {
        if (installed.isEmpty()) {
            return List.of();
        }
        List<ItemStack> copy = new ArrayList<>(installed.size());
        for (ItemStack stack : installed) {
            if (!stack.isEmpty()) {
                copy.add(stack.copy());
            }
        }
        installed.clear();
        rebuildCache();
        return copy;
    }

    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < installed.size(); i++) {
            ItemStack stack = installed.get(i);
            if (!stack.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                list.add(stack.save(registries, itemTag));
            }
        }
        CompoundTag nbt = new CompoundTag();
        nbt.put("Items", list);
        nbt.putInt("Size", getSlots());
        return nbt;
    }

    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag nbt) {
        installed.clear();
        ListTag list = nbt.getList("Items", Tag.TAG_COMPOUND);
        record IndexedStack(int slot, ItemStack stack) {}
        List<IndexedStack> parsed = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag itemTag = list.getCompound(i);
            int slot = itemTag.getInt("Slot");
            ItemStack stack = ItemStack.parseOptional(registries, itemTag);
            if (!stack.isEmpty()) {
                parsed.add(new IndexedStack(slot, stack.copyWithCount(1)));
            }
        }
        parsed.sort(Comparator.comparingInt(IndexedStack::slot));

        Set<ResourceLocation> seen = new LinkedHashSet<>();
        for (IndexedStack entry : parsed) {
            ItemStack stack = entry.stack();
            if (!LargeWorkstationModule.isUpgradeCard(stack)) {
                continue;
            }
            ResourceLocation id = ECOWorkstationModules.fromCard(stack).id();
            if (dynamic && !seen.add(id)) {
                continue;
            }
            installed.add(stack);
            if (!dynamic) {
                break;
            }
        }
        rebuildCache();
    }

    private boolean hasDuplicateModule(int targetSlot, ItemStack incoming) {
        ResourceLocation incomingId = ECOWorkstationModules.fromCard(incoming).id();
        for (int i = 0; i < installed.size(); i++) {
            if (i == targetSlot) continue;
            if (ECOWorkstationModules.fromCard(installed.get(i)).id().equals(incomingId)) {
                return true;
            }
        }
        return false;
    }

    private void rebuildCache() {
        revision++;
        if (installed.isEmpty()) {
            cachedModuleIds = Set.of(REGULAR_MODULE);
            return;
        }
        Set<ResourceLocation> ids = new LinkedHashSet<>(installed.size());
        for (ItemStack stack : installed) {
            if (!stack.isEmpty()) {
                ids.add(ECOWorkstationModules.fromCard(stack).id());
            }
        }
        cachedModuleIds = ids.isEmpty() ? Set.of(REGULAR_MODULE) : Collections.unmodifiableSet(ids);
    }

    private void rebuildCacheAndNotify() {
        rebuildCache();
        onChanged.run();
    }
}
