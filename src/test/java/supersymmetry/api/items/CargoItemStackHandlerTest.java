package supersymmetry.api.items;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CargoItemStackHandlerTest {

    private static final int MASS = 100;

    private static CargoItemStackHandler createHold(int maxVolume, int maxWeight) {
        return new CargoItemStackHandler(maxVolume, maxWeight) {

            @Override
            protected boolean isAllowed(ItemStack stack) {
                return true;
            }

            @Override
            protected int getItemMass(ItemStack stack) {
                return MASS;
            }
        };
    }

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static int insert(CargoItemStackHandler cargo, Item item, int count) {
        return cargo.insertItem(0, new ItemStack(item, count), false).getCount();
    }

    private static int removeAll(CargoItemStackHandler cargo) {
        int count = 0;
        while (!cargo.isEmpty()) {
            count += cargo.extractItem(0, 64, false).getCount();
        }
        return count;
    }

    @Test
    void fullHoldOnlyFillsUpTheLastStack() {
        CargoItemStackHandler cargo = createHold(1, Integer.MAX_VALUE);
        assertEquals(0, insert(cargo, Items.APPLE, 40));
        assertEquals(16, insert(cargo, Items.APPLE, 40));
        assertEquals(40, insert(cargo, Items.APPLE, 40));
        assertEquals(5, insert(cargo, Items.BREAD, 5));
        assertEquals(1, cargo.getCurrentVolume());
        assertEquals(64, removeAll(cargo));
        assertEquals(0, cargo.mass());
        assertEquals(0, cargo.getCurrentVolume());
    }

    @Test
    void overflowGoesIntoANewStack() {
        CargoItemStackHandler cargo = createHold(2, Integer.MAX_VALUE);
        assertEquals(0, insert(cargo, Items.APPLE, 40));
        assertEquals(0, insert(cargo, Items.APPLE, 40));
        assertEquals(2, cargo.getCurrentVolume());
        assertEquals(80, removeAll(cargo));
    }

    @Test
    void weightLimitAppliesToOverflow() {
        CargoItemStackHandler cargo = createHold(4, 70 * MASS);
        assertEquals(0, insert(cargo, Items.APPLE, 60));
        assertEquals(10, insert(cargo, Items.APPLE, 20));
        assertEquals(70 * MASS, cargo.mass());
        assertEquals(1, insert(cargo, Items.APPLE, 1));
        assertEquals(70, removeAll(cargo));
    }

    @Test
    void unstackableItemsTakeOneSlotEach() {
        CargoItemStackHandler cargo = createHold(2, Integer.MAX_VALUE);
        assertEquals(0, insert(cargo, Items.IRON_SWORD, 1));
        assertEquals(0, insert(cargo, Items.IRON_SWORD, 1));
        assertEquals(1, insert(cargo, Items.IRON_SWORD, 1));
        assertEquals(2, removeAll(cargo));
    }

    @Test
    void doesNotKeepTheInsertedStack() {
        CargoItemStackHandler cargo = createHold(2, Integer.MAX_VALUE);
        ItemStack stack = new ItemStack(Items.APPLE, 10);
        assertEquals(0, cargo.insertItem(0, stack, true).getCount());
        assertTrue(cargo.isEmpty());
        cargo.insertItem(0, stack, false);
        stack.setCount(64);
        assertEquals(10, removeAll(cargo));
    }

    @Test
    void movingToAFullHoldLeavesTheRest() {
        CargoItemStackHandler from = createHold(4, Integer.MAX_VALUE);
        insert(from, Items.APPLE, 64);
        insert(from, Items.APPLE, 64);
        insert(from, Items.BREAD, 10);
        CargoItemStackHandler to = createHold(1, Integer.MAX_VALUE);
        from.moveTo(to, stack -> stack.getItem() == Items.APPLE);
        assertEquals(1, to.getCurrentVolume());
        assertEquals(2, from.getCurrentVolume());
        assertEquals(74 * MASS, from.mass());
        assertEquals(74, removeAll(from));
        assertEquals(64, removeAll(to));
    }
}
