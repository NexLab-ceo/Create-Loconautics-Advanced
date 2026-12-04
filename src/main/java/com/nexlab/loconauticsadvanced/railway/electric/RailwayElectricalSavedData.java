package com.nexlab.loconauticsadvanced.railway.electric;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Overworld-persistent electrical topology shared by all dimensions.
 * Mutations are server-thread operations and mark the SavedData dirty.
 */
public final class RailwayElectricalSavedData extends SavedData {
    private static final String DATA_ID = "loconautics_advanced_electrical";
    private static final int SCHEMA = 1;

    private final Map<String, ElectricPowerNetwork.Section> sections = new LinkedHashMap<>();
    private final Map<String, ElectricPowerNetwork.Link> links = new LinkedHashMap<>();
    private final Map<String, ElectricPowerNetwork.Substation> substations = new LinkedHashMap<>();

    public static SavedData.Factory<RailwayElectricalSavedData> factory() {
        return new SavedData.Factory<>(RailwayElectricalSavedData::new, RailwayElectricalSavedData::load);
    }

    public static RailwayElectricalSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(factory(), DATA_ID);
    }

    public synchronized List<ElectricPowerNetwork.Section> sections() {
        return List.copyOf(sections.values());
    }

    public synchronized List<ElectricPowerNetwork.Link> links() {
        return List.copyOf(links.values());
    }

    public synchronized List<ElectricPowerNetwork.Substation> substations() {
        return List.copyOf(substations.values());
    }

    public synchronized void putSection(ElectricPowerNetwork.Section section) {
        Objects.requireNonNull(section, "section");
        sections.put(section.id(), section);
        setDirty();
    }

    public synchronized void putLink(ElectricPowerNetwork.Link link) {
        Objects.requireNonNull(link, "link");
        requireSection(link.firstSection());
        requireSection(link.secondSection());
        links.put(linkKey(link.firstSection(), link.secondSection()), link);
        setDirty();
    }

    public synchronized void putSubstation(ElectricPowerNetwork.Substation substation) {
        Objects.requireNonNull(substation, "substation");
        requireSection(substation.sectionId());
        substations.put(substation.id(), substation);
        setDirty();
    }

    public synchronized void removeSection(String sectionId) {
        if (sections.remove(sectionId) == null) {
            return;
        }
        links.entrySet().removeIf(entry ->
                entry.getValue().firstSection().equals(sectionId)
                        || entry.getValue().secondSection().equals(sectionId));
        substations.entrySet().removeIf(entry -> entry.getValue().sectionId().equals(sectionId));
        setDirty();
    }

    public synchronized void removeLink(String firstSection, String secondSection) {
        if (links.remove(linkKey(firstSection, secondSection)) != null) {
            setDirty();
        }
    }

    public synchronized void removeSubstation(String id) {
        if (substations.remove(id) != null) {
            setDirty();
        }
    }

    public synchronized ElectricPowerNetwork.Snapshot evaluate(
            ElectricPowerNetwork network, Collection<ElectricPowerNetwork.TrainLoad> loads) {
        Objects.requireNonNull(network, "network");
        return network.evaluate(sections.values(), links.values(), substations.values(), loads);
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Schema", SCHEMA);

        ListTag sectionList = new ListTag();
        for (ElectricPowerNetwork.Section section : sections.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Id", section.id());
            entry.putInt("Voltage", section.voltage());
            entry.putLong("MaxPower", section.maxPower());
            entry.putBoolean("Enabled", section.enabled());
            sectionList.add(entry);
        }
        tag.put("Sections", sectionList);

        ListTag linkList = new ListTag();
        for (ElectricPowerNetwork.Link link : links.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("First", link.firstSection());
            entry.putString("Second", link.secondSection());
            entry.putBoolean("Enabled", link.enabled());
            linkList.add(entry);
        }
        tag.put("Links", linkList);

        ListTag substationList = new ListTag();
        for (ElectricPowerNetwork.Substation substation : substations.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Id", substation.id());
            entry.putString("Section", substation.sectionId());
            entry.putInt("Voltage", substation.voltage());
            entry.putLong("MaxPower", substation.maxPower());
            entry.putBoolean("Enabled", substation.enabled());
            substationList.add(entry);
        }
        tag.put("Substations", substationList);
        return tag;
    }

    private static RailwayElectricalSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        RailwayElectricalSavedData data = new RailwayElectricalSavedData();
        if (tag.getInt("Schema") != SCHEMA) {
            return data;
        }

        ListTag sectionList = tag.getList("Sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < sectionList.size(); i++) {
            CompoundTag entry = sectionList.getCompound(i);
            try {
                ElectricPowerNetwork.Section section = new ElectricPowerNetwork.Section(
                        entry.getString("Id"),
                        entry.getInt("Voltage"),
                        entry.getLong("MaxPower"),
                        entry.getBoolean("Enabled")
                );
                data.sections.put(section.id(), section);
            } catch (RuntimeException ignored) {
                // Invalid persisted entries are discarded; they cannot power a route.
            }
        }

        ListTag linkList = tag.getList("Links", Tag.TAG_COMPOUND);
        for (int i = 0; i < linkList.size(); i++) {
            CompoundTag entry = linkList.getCompound(i);
            try {
                ElectricPowerNetwork.Link link = new ElectricPowerNetwork.Link(
                        entry.getString("First"),
                        entry.getString("Second"),
                        entry.getBoolean("Enabled")
                );
                if (data.sections.containsKey(link.firstSection())
                        && data.sections.containsKey(link.secondSection())) {
                    data.links.put(linkKey(link.firstSection(), link.secondSection()), link);
                }
            } catch (RuntimeException ignored) {
                // Broken links are dropped, leaving the network safely isolated.
            }
        }

        ListTag substationList = tag.getList("Substations", Tag.TAG_COMPOUND);
        for (int i = 0; i < substationList.size(); i++) {
            CompoundTag entry = substationList.getCompound(i);
            try {
                ElectricPowerNetwork.Substation substation = new ElectricPowerNetwork.Substation(
                        entry.getString("Id"),
                        entry.getString("Section"),
                        entry.getInt("Voltage"),
                        entry.getLong("MaxPower"),
                        entry.getBoolean("Enabled")
                );
                if (data.sections.containsKey(substation.sectionId())) {
                    data.substations.put(substation.id(), substation);
                }
            } catch (RuntimeException ignored) {
                // Invalid sources are dropped; no phantom supply is introduced.
            }
        }
        return data;
    }

    private void requireSection(String sectionId) {
        if (!sections.containsKey(sectionId)) {
            throw new IllegalArgumentException("Unknown electrical section: " + sectionId);
        }
    }

    private static String linkKey(String first, String second) {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        return first.compareTo(second) <= 0 ? first + "<->" + second : second + "<->" + first;
    }

    private RailwayElectricalSavedData() {
    }
}
