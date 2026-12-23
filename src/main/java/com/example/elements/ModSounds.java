package com.example.elements;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> REGISTER =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ElementsMod.ID);

    public static final RegistryObject<SoundEvent> IMPACT = add("impact"), SELECT = add("select"),
            QUEST = add("quest"), HOVER = add("hover");

    private static final RegistryObject<SoundEvent>[] CAST = byElement("_cast");
    private static final RegistryObject<SoundEvent>[] ULT = byElement("_ult");

    private static RegistryObject<SoundEvent> add(String name) {
        return REGISTER.register(name, () -> new SoundEvent(new ResourceLocation(ElementsMod.ID, name)));
    }

    @SuppressWarnings("unchecked")
    private static RegistryObject<SoundEvent>[] byElement(String suffix) {
        RegistryObject<SoundEvent>[] result = new RegistryObject[Element.values().length];
        for (Element e : Element.values()) result[e.ordinal()] = add(e.name().toLowerCase(java.util.Locale.ROOT) + suffix);
        return result;
    }

    public static SoundEvent cast(Element e) {
        return CAST[e.ordinal()].get();
    }

    public static SoundEvent ult(Element e) {
        return ULT[e.ordinal()].get();
    }
}
