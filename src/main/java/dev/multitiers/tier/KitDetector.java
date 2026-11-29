package dev.multitiers.tier;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class KitDetector {
   private static final Item[] NETH_ARMOR = new Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
   private static final Item[] DIA_ARMOR = new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
   private static final Item[] IRON_ARMOR = new Item[]{Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
   private static final Item[] CHAIN_ARMOR = new Item[]{Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
   private static final Item[] LEATHER_ARMOR = new Item[]{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
   private static final Item[] GOLD_ARMOR = new Item[]{Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
   private static final Item[] NETH_SWORD_AXE = new Item[]{Items.NETHERITE_SWORD, Items.NETHERITE_AXE};
   private static final Item[] NETH_TOOLS = new Item[]{Items.NETHERITE_SWORD, Items.NETHERITE_AXE, Items.NETHERITE_PICKAXE};
   private static final Item[] DIA_TOOLS = new Item[]{Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE};
   private static final Item[] CRYSTAL_GEAR = new Item[]{Items.END_CRYSTAL, Items.OBSIDIAN, Items.RESPAWN_ANCHOR, Items.GLOWSTONE};
   private static final List<KitDetector.Rule> RULES = buildRules();
   private static final Map<TierList, String> ACTIVE = new EnumMap<>(TierList.class);

   private KitDetector() {
   }

   static void forget(boolean subtiers) {
      ACTIVE.keySet().removeIf(list -> list == TierList.SUBTIERS == subtiers);
   }

   public static String active(TierList list) {
      return ACTIVE.get(list);
   }

   public static List<String> update(Player player) {
      List<ItemStack> stacks = new ArrayList<>();

      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack s = player.getInventory().getItem(i);
         if (!s.isEmpty()) {
            stacks.add(s);
         }
      }

      KitDetector.Kit mainKit = null;
      KitDetector.Kit subKit = null;

      for (KitDetector.Rule rule : RULES) {
         if (rule.matches(stacks)) {
            if (rule.kit.subtiers()) {
               subKit = KitPick.pickSub(subKit, rule.kit);
            } else {
               mainKit = KitPick.pickMain(mainKit, rule.kit);
            }
         }
      }

      mainKit = KitPick.finishMain(mainKit);
      subKit = KitPick.finishSub(subKit);
      List<String> changes = new ArrayList<>();

      for (TierList list : TierList.values()) {
         KitDetector.Kit kit = list == TierList.SUBTIERS ? subKit : mainKit;
         String mode = kit == null ? null : modeFor(list, kit);
         if (mode != null && !mode.equals(ACTIVE.get(list))) {
            ACTIVE.put(list, mode);
            changes.add(list.mode(mode).title());
         }
      }

      return changes;
   }

   private static String modeFor(TierList list, KitDetector.Kit kit) {
      return switch (list) {
         case MCTIERS -> {
            switch (kit) {
               case VANILLA:
                  yield "vanilla";
               case SWORD:
                  yield "sword";
               case UHC:
                  yield "uhc";
               case POT:
                  yield "pot";
               case NETH_POT:
                  yield "nethop";
               case SMP:
                  yield "smp";
               case AXE:
                  yield "axe";
               case MACE:
                  yield "mace";
               default:
                  yield null;
            }
         }
         case PVPTIERS -> {
            switch (kit) {
               case VANILLA:
                  yield "crystal";
               case SWORD:
                  yield "sword";
               case UHC:
                  yield "uhc";
               case POT:
                  yield "pot";
               case NETH_POT:
                  yield "neth_pot";
               case SMP:
                  yield "smp";
               case AXE:
                  yield "axe";
               case MACE:
                  yield "mace";
               default:
                  yield null;
            }
         }
         case SUBTIERS -> {
            switch (kit) {
               case MINECART:
                  yield "minecart";
               case DIA_VANILLA:
                  yield "dia_crystal";
               case DEBUFF:
                  yield "debuff";
               case ELYTRA:
                  yield "elytra";
               case SPEED:
                  yield "speed";
               case CREEPER:
                  yield "creeper";
               case MANHUNT:
                  yield "manhunt";
               case DIA_SMP:
                  yield "dia_smp";
               case BOW:
                  yield "bow";
               case BED:
                  yield "bed";
               case OG_VANILLA:
                  yield "og_vanilla";
               case TRIDENT:
                  yield "trident";
               default:
                  yield null;
            }
         }
         case MCPVP -> {
            switch (kit) {
               case VANILLA:
                  yield "crystal";
               case SWORD:
                  yield "sword";
               case UHC:
                  yield "uhc";
               case POT:
                  yield "pot";
               case NETH_POT:
                  yield "netherite-pot";
               case SMP:
                  yield "smp";
               case AXE:
               default:
                  yield null;
               case MACE:
                  yield "mace";
            }
         }
         case MACE_SUBMODES -> null;
         case TIERTESTS -> {
            switch (kit) {
               case VANILLA:
                  yield "crystal";
               case SWORD:
                  yield "sword";
               case UHC:
                  yield "uhc";
               case POT:
               case AXE:
               default:
                  yield null;
               case NETH_POT:
                  yield "neth";
               case SMP:
                  yield "smp";
               case MACE:
                  yield "mace";
            }
         }
         case PVPHQ -> {
            switch (kit) {
               case VANILLA:
                  yield "vanilla";
               case SWORD:
                  yield "sword";
               case UHC:
                  yield "uhc";
               case POT:
                  yield "pot";
               case NETH_POT:
                  yield "netherite_pot";
               case SMP:
                  yield "smp";
               case AXE:
                  yield "axe";
               case MACE:
                  yield "mace";
               default:
                  yield null;
            }
         }
      };
   }

   private static List<KitDetector.Rule> buildRules() {
      List<KitDetector.Rule> r = new ArrayList<>();
      Item[] netheriteAll = join(NETH_TOOLS, NETH_ARMOR);
      Item[] diamondAll = join(DIA_TOOLS, DIA_ARMOR);
      Item[] netherSwordAxeArmor = join(NETH_SWORD_AXE, NETH_ARMOR);
      r.add(rule(KitDetector.Kit.VANILLA, needs(any(CRYSTAL_GEAR), ench(Items.NETHERITE_SWORD), ench(NETH_ARMOR))));
      r.add(
         rule(
            KitDetector.Kit.SWORD,
            needs(any(Items.DIAMOND_SWORD), any(DIA_ARMOR)),
            Items.DIAMOND_AXE,
            Items.COBWEB,
            Items.SHIELD,
            Items.ENDER_PEARL,
            Items.EXPERIENCE_BOTTLE,
            Items.SPLASH_POTION,
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.UHC,
            needs(
               any(Items.SHIELD, Items.GOLDEN_APPLE, Items.LAVA_BUCKET, Items.WATER_BUCKET, Items.COBWEB),
               ench(Items.BOW, Items.CROSSBOW, Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_BOOTS),
               new KitDetector.Need(s -> s.is(Items.DIAMOND_LEGGINGS) || s.is(Items.IRON_LEGGINGS), true)
            ),
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.POT,
            needs(any(Items.COOKED_BEEF, Items.SPLASH_POTION), ench(Items.DIAMOND_SWORD), ench(DIA_ARMOR)),
            Items.DIAMOND_AXE,
            Items.GOLDEN_APPLE,
            Items.SHIELD,
            Items.COBWEB,
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.NETH_POT,
            needs(any(Items.GOLDEN_APPLE, Items.SPLASH_POTION, Items.TOTEM_OF_UNDYING, Items.EXPERIENCE_BOTTLE), ench(Items.NETHERITE_SWORD), ench(NETH_ARMOR)),
            Items.ENDER_PEARL,
            Items.SHIELD,
            Items.NETHERITE_AXE,
            Items.NETHERITE_PICKAXE,
            diamondAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.SMP,
            needs(
               any(Items.GOLDEN_APPLE, Items.SPLASH_POTION, Items.TOTEM_OF_UNDYING, Items.EXPERIENCE_BOTTLE, Items.ENDER_PEARL, Items.SHIELD),
               ench(netherSwordAxeArmor)
            ),
            diamondAll,
            Items.NETHERITE_PICKAXE,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.AXE,
            needs(unench(Items.BOW, Items.CROSSBOW, Items.SHIELD, Items.DIAMOND_SWORD, Items.DIAMOND_AXE), unench(DIA_ARMOR)),
            Items.ENDER_PEARL,
            Items.COBWEB,
            Items.GOLDEN_APPLE,
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.MACE,
            needs(
               any(Items.GOLDEN_APPLE, Items.SPLASH_POTION, Items.TOTEM_OF_UNDYING, Items.ENDER_PEARL, Items.WIND_CHARGE, Items.ELYTRA, Items.SHIELD),
               ench(Items.MACE),
               ench(netherSwordAxeArmor)
            ),
            Items.EXPERIENCE_BOTTLE,
            Items.NETHERITE_PICKAXE,
            diamondAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.MINECART,
            needs(
               any(Items.TNT_MINECART, Items.COBWEB, Items.SPLASH_POTION),
               new KitDetector.Need(s -> s.is(Items.RAIL) || s.is(Items.POWERED_RAIL), null),
               ench(netherSwordAxeArmor)
            ),
            Items.SHIELD,
            Items.MACE,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.DIA_VANILLA,
            needs(any(CRYSTAL_GEAR), ench(Items.DIAMOND_SWORD), ench(DIA_ARMOR)),
            Items.NETHERITE_SWORD,
            Items.NETHERITE_PICKAXE,
            NETH_ARMOR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.DEBUFF,
            needs(any(Items.SPLASH_POTION, Items.GOLDEN_CARROT, Items.ENDER_PEARL, Items.CROSSBOW), unench(Items.STONE_SWORD), ench(LEATHER_ARMOR)),
            Items.SHIELD,
            Items.TOTEM_OF_UNDYING,
            Items.EXPERIENCE_BOTTLE,
            diamondAll,
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.ELYTRA,
            needs(
               any(
                  Items.COBWEB,
                  Items.SPLASH_POTION,
                  Items.GOLDEN_APPLE,
                  Items.TOTEM_OF_UNDYING,
                  Items.WIND_CHARGE,
                  Items.ENDER_PEARL,
                  Items.ELYTRA,
                  Items.MACE,
                  Items.LEATHER_CHESTPLATE
               ),
               ench(Items.CROSSBOW, Items.BOW, Items.NETHERITE_SWORD, Items.NETHERITE_AXE)
            ),
            Items.EXPERIENCE_BOTTLE,
            NETH_ARMOR,
            DIA_ARMOR,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.SPEED,
            needs(unench(Items.DIAMOND_SWORD), ench(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.IRON_LEGGINGS, Items.DIAMOND_BOOTS)),
            Items.DIAMOND_AXE,
            Items.COBWEB,
            Items.SHIELD,
            Items.ENDER_PEARL,
            Items.EXPERIENCE_BOTTLE,
            Items.SPLASH_POTION,
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.CREEPER,
            needs(
               any(
                  Items.COBWEB,
                  Items.CREEPER_SPAWN_EGG,
                  Items.WATER_BUCKET,
                  Items.TNT,
                  Items.GOLDEN_APPLE,
                  Items.TOTEM_OF_UNDYING,
                  Items.ENDER_PEARL,
                  Items.SHIELD,
                  Items.STONE_AXE
               ),
               ench(Items.CROSSBOW, Items.BOW, Items.STONE_SWORD),
               ench(CHAIN_ARMOR)
            ),
            Items.ELYTRA,
            Items.WIND_CHARGE,
            Items.EXPERIENCE_BOTTLE,
            Items.SPLASH_POTION,
            diamondAll,
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.MANHUNT,
            needs(
               any(
                  Items.COBWEB,
                  Items.WATER_BUCKET,
                  Items.LAVA_BUCKET,
                  Items.SPONGE,
                  Items.TNT,
                  Items.GOLDEN_APPLE,
                  Items.SLIME_BLOCK,
                  Items.FLINT_AND_STEEL,
                  Items.ENDER_PEARL,
                  Items.SHIELD,
                  Items.IRON_AXE
               ),
               unench(Items.CROSSBOW, Items.BOW),
               ench(Items.IRON_SWORD, Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.IRON_BOOTS)
            ),
            Items.TOTEM_OF_UNDYING,
            Items.WIND_CHARGE,
            Items.EXPERIENCE_BOTTLE,
            Items.SPLASH_POTION,
            Items.DIAMOND_SWORD,
            Items.DIAMOND_AXE,
            Items.DIAMOND_HELMET,
            Items.DIAMOND_BOOTS,
            netheriteAll,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.DIA_SMP,
            needs(
               any(
                  Items.GOLDEN_APPLE,
                  Items.WATER_BUCKET,
                  Items.COBWEB,
                  Items.CHORUS_FRUIT,
                  Items.SPLASH_POTION,
                  Items.TOTEM_OF_UNDYING,
                  Items.EXPERIENCE_BOTTLE,
                  Items.ENDER_PEARL,
                  Items.SHIELD
               ),
               ench(Items.DIAMOND_SWORD, Items.DIAMOND_AXE),
               ench(DIA_ARMOR)
            ),
            Items.WIND_CHARGE,
            netherSwordAxeArmor,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.BOW,
            needs(ench(Items.BOW), any(Items.ARROW), ench(IRON_ARMOR)),
            Items.ELYTRA,
            Items.WIND_CHARGE,
            Items.EXPERIENCE_BOTTLE,
            Items.SPLASH_POTION,
            Items.ENDER_PEARL,
            Items.SHIELD,
            Items.TOTEM_OF_UNDYING,
            diamondAll,
            netherSwordAxeArmor,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.BED,
            needs(
               any(Items.TOTEM_OF_UNDYING, Items.EXPERIENCE_BOTTLE, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.OBSIDIAN),
               new KitDetector.Need(s -> s.is(ItemTags.BEDS), null),
               ench(Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE),
               ench(NETH_ARMOR)
            ),
            Items.WIND_CHARGE,
            Items.MACE,
            Items.SHIELD,
            Items.END_CRYSTAL,
            Items.RESPAWN_ANCHOR,
            Items.GLOWSTONE
         )
      );
      r.add(
         rule(
            KitDetector.Kit.OG_VANILLA,
            needs(
               any(Items.COOKED_BEEF, Items.GOLDEN_APPLE, Items.SPLASH_POTION, Items.ENDER_PEARL),
               ench(Items.BOW, Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE),
               ench(DIA_ARMOR)
            ),
            Items.ELYTRA,
            Items.WIND_CHARGE,
            Items.CROSSBOW,
            Items.COBWEB,
            Items.WATER_BUCKET,
            Items.LAVA_BUCKET,
            Items.SHIELD,
            Items.TOTEM_OF_UNDYING,
            Items.DIAMOND_AXE,
            netherSwordAxeArmor,
            CRYSTAL_GEAR
         )
      );
      r.add(
         rule(
            KitDetector.Kit.TRIDENT,
            needs(
               any(Items.COBWEB, Items.WATER_BUCKET, Items.GOLDEN_APPLE, Items.SPONGE, Items.TOTEM_OF_UNDYING),
               unench(Items.TURTLE_HELMET),
               ench(Items.SHEARS, Items.TRIDENT),
               ench(GOLD_ARMOR)
            ),
            Items.ELYTRA,
            Items.WIND_CHARGE,
            Items.CROSSBOW,
            Items.LAVA_BUCKET,
            Items.SHIELD,
            diamondAll,
            netherSwordAxeArmor,
            CRYSTAL_GEAR
         )
      );
      return List.copyOf(r);
   }

   private static List<KitDetector.Need> needs(Object... parts) {
      List<KitDetector.Need> out = new ArrayList<>();

      for (Object part : parts) {
         if (part instanceof KitDetector.Need need) {
            out.add(need);
         } else if (part instanceof List<?> list) {
            list.forEach(n -> out.add((KitDetector.Need)n));
         }
      }

      return out;
   }

   private static List<KitDetector.Need> any(Object... items) {
      return makeNeeds(null, items);
   }

   private static List<KitDetector.Need> ench(Object... items) {
      return makeNeeds(true, items);
   }

   private static List<KitDetector.Need> unench(Object... items) {
      return makeNeeds(false, items);
   }

   private static List<KitDetector.Need> makeNeeds(Boolean enchanted, Object... items) {
      List<KitDetector.Need> out = new ArrayList<>();

      for (Item item : flatten(items)) {
         out.add(new KitDetector.Need(s -> s.is(item), enchanted));
      }

      return out;
   }

   private static KitDetector.Rule rule(KitDetector.Kit kit, List<KitDetector.Need> needs, Object... forbidden) {
      return new KitDetector.Rule(kit, List.copyOf(needs), new HashSet<>(flatten(forbidden)));
   }

   private static List<Item> flatten(Object... parts) {
      List<Item> out = new ArrayList<>();

      for (Object part : parts) {
         if (part instanceof Item item) {
            out.add(item);
         } else if (part instanceof Item[] items) {
            out.addAll(List.of(items));
         }
      }

      return out;
   }

   private static Item[] join(Item[] a, Item[] b) {
      Item[] out = new Item[a.length + b.length];
      System.arraycopy(a, 0, out, 0, a.length);
      System.arraycopy(b, 0, out, a.length, b.length);
      return out;
   }

   public static enum Kit {
      VANILLA,
      SWORD,
      UHC,
      POT,
      NETH_POT,
      SMP,
      AXE,
      MACE,
      MINECART,
      DIA_VANILLA,
      DEBUFF,
      ELYTRA,
      SPEED,
      CREEPER,
      MANHUNT,
      DIA_SMP,
      BOW,
      BED,
      OG_VANILLA,
      TRIDENT;

      boolean subtiers() {
         return this.ordinal() >= MINECART.ordinal();
      }
   }

   private record Need(Predicate<ItemStack> match, Boolean enchanted) {
      boolean satisfiedBy(List<ItemStack> stacks) {
         for (ItemStack s : stacks) {
            if (this.match.test(s) && (this.enchanted == null || s.isEnchanted() == this.enchanted)) {
               return true;
            }
         }

         return false;
      }
   }

   private record Rule(KitDetector.Kit kit, List<KitDetector.Need> needs, Set<Item> forbidden) {
      boolean matches(List<ItemStack> stacks) {
         for (ItemStack s : stacks) {
            if (this.forbidden.contains(s.getItem())) {
               return false;
            }
         }

         for (KitDetector.Need need : this.needs) {
            if (!need.satisfiedBy(stacks)) {
               return false;
            }
         }

         return true;
      }
   }
}
