package com.jason.npcs;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;

import java.util.Random;

@Mod(NpcsMod.ID)
public class NpcsMod {
    public static final String ID = "npcs";
    private static final DeferredRegister<EntityType<?>> ENTIDADES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<Item> ITENS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    public static final RegistryObject<EntityType<Npc>> NPC = ENTIDADES.register("npc",
            () -> EntityType.Builder.<Npc>of(Npc::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build("npc"));
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);
    public static final RegistryObject<MenuType<MenuEquip>> MENU_EQUIP =
            MENUS.register("equipamentos", () -> IForgeMenuType.create(MenuEquip::new));
    public static final RegistryObject<Item> ANEL_PRATA =
            ITENS.register("anel_prata", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> OVO = ITENS.register("npc_spawn_egg",
            () -> new ForgeSpawnEggItem(NPC, 0xC06040, 0x4060C0, new Item.Properties()));

    public NpcsMod() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTIDADES.register(bus);
        ITENS.register(bus);
        MENUS.register(bus);
        Rede.registrar();
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(NPC.get(), Npc.atributos().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(OVO);
        });
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                SpawnPlacements.register(NPC.get(), SpawnPlacements.Type.ON_GROUND,
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Npc::podeNascer)));
        MinecraftForge.EVENT_BUS.register(NpcsMod.class);
    }

    /** Reforço de spawn perto dos jogadores, principalmente onde já há aldeões (vilas). */
    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        var servidor = ev.getServer();
        if (servidor.getTickCount() % 600 != 0) return;
        Random r = new Random();
        for (ServerPlayer p : servidor.getPlayerList().getPlayers()) {
            if (!(p.level() instanceof ServerLevel mundo)) continue;
            long perto = mundo.getEntitiesOfClass(Npc.class, p.getBoundingBox().inflate(64)).size();
            boolean vila = !mundo.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,
                    p.getBoundingBox().inflate(48)).isEmpty();
            if (perto >= (vila ? 8 : 4)) continue;
            if (r.nextDouble() > (vila ? 0.85 : 0.35)) continue;
            double ang = r.nextDouble() * Math.PI * 2, dist = 24 + r.nextDouble() * 24;
            int x = (int) (p.getX() + Math.cos(ang) * dist), z = (int) (p.getZ() + Math.sin(ang) * dist);
            int y = mundo.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!mundo.getBlockState(pos.below()).isSolid() || !mundo.getBlockState(pos).isAir()) continue;
            Npc npc = NPC.get().create(mundo);
            if (npc == null) continue;
            npc.moveTo(x + 0.5, y, z + 0.5, r.nextFloat() * 360, 0);
            mundo.addFreshEntity(npc);
        }
    }
}
