package banshee;


import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import org.apache.log4j.Logger;


public class BansheePlugin extends BaseModPlugin {
    private static final Logger LOG = Global.getLogger(BansheePlugin.class);


    static final String FACTION = "tritachyon";
    static final String HULL = "banshee_banshee";
    static final String VARIANT = "banshee_banshee_Standard";
    static final String REVENANT = "revenant";
    static final String ADF_ID = "augmentedengines";
    static final String INSULATED_ID = "insulatedengine";
    static final String FX_ID = "banshee_fleet_effect";


    static final int MIN_PHASE_SHIPS = 4;
    static final int TWO_BANSHEE_PHASE = 7;


    static final float LARGE_TRADER_POINTS = 150f;
    static final float TRADER_CHANCE = 0.10f;
    static final float SMUGGLER_CHANCE = 0.70f;
    static final float REVENANT_CHANCE_BONUS = 0.20f;


    static final float NPC_BURN_BONUS = 2f;
    static final float NPC_STEALTH_MULT = 0.88f;


    static float phaseChance(int phaseShips) {
        if (phaseShips < MIN_PHASE_SHIPS) return 0f;
        switch (phaseShips) {
            case 4:  return 0.30f;
            case 5:  return 0.60f;
            case 6:  return 0.85f;
            default: return 0.95f;
        }
    }


    @Override
    public void onApplicationLoad() {
        LOG.info("BANSHEE: [plugin] onApplicationLoad");
    }


    @Override
    public void onGameLoad(boolean newGame) {
        try {
            FactionAPI tt = Global.getSector().getFaction(FACTION);
            if (tt != null) {
                tt.addKnownShip(HULL, false);
                LOG.info("BANSHEE: " + FACTION + " knows banshee = " + tt.knowsShip(HULL));
            } else {
                LOG.warn("BANSHEE: faction " + FACTION + " not found, skipping known ship and spawn listener");
            }
            Global.getSector().addTransientScript(new BansheeFleetEffect());
            if (tt != null) {
                Global.getSector().addTransientListener(new SpawnListener());
            }
        } catch (Throwable t) {
            LOG.error("BANSHEE: onGameLoad setup failed", t);
        }
    }


    private static class SpawnListener extends BaseCampaignEventListener {
        SpawnListener() {
            super(false);
        }


        private boolean addBanshee(CampaignFleetAPI fleet) {
            FleetMemberAPI b = fleet.getFleetData().addFleetMember(VARIANT);
            if (b == null) return false;
            b.getRepairTracker().setCR(b.getRepairTracker().getMaxCR());
            fleet.getFleetData().sort();
            return true;
        }


        /* DISABLED: augmented/insulated engine refit did not work
        private void refit(FleetMemberAPI m, ShipVariantAPI v, MutableCharacterStatsAPI stats, String fleetName) {
            int before = v.getUnusedOP(stats);

            if (v.getHullMods().contains(ADF_ID)) {
                v.removeMod(ADF_ID);
                v.removePermaMod(ADF_ID);
                LOG.info("BANSHEE: stripped ADF from " + m.getShipName() + " in " + fleetName);
            }
            if (!v.getHullMods().contains(INSULATED_ID)) {
                v.addPermaMod(INSULATED_ID);
            }

            int after = v.getUnusedOP(stats);
            LOG.info("BANSHEE: OP " + m.getShipName() + " before=" + before + " after=" + after);

            int guard = 200;
            while (after < 0 && guard-- > 0) {
                if (v.getNumFluxVents() > 0) {
                    v.setNumFluxVents(v.getNumFluxVents() - 1);
                } else if (v.getNumFluxCapacitors() > 0) {
                    v.setNumFluxCapacitors(v.getNumFluxCapacitors() - 1);
                } else {
                    break;
                }
                after = v.getUnusedOP(stats);
            }

            int max;
            switch (v.getHullSize()) {
                case FRIGATE: max = 10; break;
                case DESTROYER: max = 20; break;
                case CRUISER: max = 30; break;
                default: max = 50; break;
            }

            int budget = Math.max(0, Math.min(after, after - before));
            int addV = Math.max(0, Math.min(budget, max - v.getNumFluxVents()));
            v.setNumFluxVents(v.getNumFluxVents() + addV);
            budget -= addV;
            int addC = Math.max(0, Math.min(budget, max - v.getNumFluxCapacitors()));
            v.setNumFluxCapacitors(v.getNumFluxCapacitors() + addC);
        }
        */


        @Override
        public void reportFleetSpawned(CampaignFleetAPI fleet) {
            try {
                if (fleet != null && fleet.getFleetData() != null) {
                    int ph = 0;
                    for (FleetMemberAPI pm : fleet.getFleetData().getMembersListCopy()) {
                        if (!pm.isFighterWing() && pm.getHullSpec().isPhase()) ph++;
                    }
                    if (ph >= 4) LOG.info("BANSHEE: PHASE FLEET name=" + fleet.getName()
                            + " faction=" + (fleet.getFaction() != null ? fleet.getFaction().getId() : "null")
                            + " phase=" + ph);
                }


                if (fleet == null || fleet.isPlayerFleet()) return;
                if (fleet.getFaction() == null || !FACTION.equals(fleet.getFaction().getId())) return;
                if (fleet.getFleetData() == null) return;


                boolean hasRevenant = false;
                int phase = 0, total = 0, banshees = 0;
                for (FleetMemberAPI m : fleet.getFleetData().getMembersListCopy()) {
                    if (m.isFighterWing()) continue;
                    total++;
                    if (HULL.equals(m.getHullId())) banshees++;
                    if (REVENANT.equals(m.getHullId())) hasRevenant = true;
                    if (m.getHullSpec().isPhase()) phase++;
                }


                float fp = fleet.getFleetPoints();
                String type = fleet.getMemoryWithoutUpdate().getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
                boolean smuggler = FleetTypes.TRADE_SMUGGLER.equals(type);
                boolean trader = smuggler
                        || FleetTypes.TRADE.equals(type)
                        || FleetTypes.TRADE_SMALL.equals(type)
                        || FleetTypes.TRADE_LINER.equals(type);


                if (total >= 5 && phase == total) {
                    while (banshees < 2) {
                        if (!addBanshee(fleet)) break;
                        banshees++;
                    }
                    LOG.info("BANSHEE: phase-only fleet " + fleet.getName() + " now has " + banshees + " Banshees");
                }


                if (banshees == 0 && !fleet.getMemoryWithoutUpdate().getBoolean(MemFlags.ENTITY_MISSION_IMPORTANT)) {
                    float chance = 0f;
                    if (phase >= MIN_PHASE_SHIPS) {
                        chance = phaseChance(phase);
                    }
                    if (smuggler) chance = Math.max(chance, SMUGGLER_CHANCE);
                    else if (trader) chance = Math.max(chance, TRADER_CHANCE);
                    if (trader && hasRevenant) chance = Math.min(1f, chance + REVENANT_CHANCE_BONUS);


                    LOG.info("BANSHEE: spawn check fp=" + fp + " phase=" + phase + " total=" + total
                            + " type=" + type
                            + " trader=" + trader + " smuggler=" + smuggler + " revenant=" + hasRevenant
                            + " chance=" + chance);
                    if (Math.random() <= chance) {
                        if (addBanshee(fleet)) {
                            banshees++;
                            LOG.info("BANSHEE: added Banshee to Tri-Tachyon fleet " + fleet.getName());
                        }
                    }
                }


                if (banshees == 1) {
                    boolean bigTrader = trader && fp >= LARGE_TRADER_POINTS;
                    boolean phaseHeavy = phase >= TWO_BANSHEE_PHASE;
                    if (bigTrader || phaseHeavy) {
                        if (addBanshee(fleet)) {
                            banshees++;
                            LOG.info("BANSHEE: added second Banshee to " + fleet.getName()
                                    + " fp=" + fp + " phase=" + phase + " trader=" + trader);
                        }
                    }
                }


                if (banshees == 0) return;


                /* DISABLED: engine refit loop
                MutableCharacterStatsAPI stats = (fleet.getCommander() != null)
                        ? fleet.getCommander().getStats()
                        : Global.getSector().getPlayerPerson().getStats();

                for (FleetMemberAPI m : fleet.getFleetData().getMembersListCopy()) {
                    if (m.isFighterWing() || m.getVariant() == null) continue;
                    if (HULL.equals(m.getHullId())) continue;
                    refit(m, m.getVariant(), stats, fleet.getName());
                }
                */


                fleet.getStats().getFleetwideMaxBurnMod().modifyFlat(FX_ID, NPC_BURN_BONUS, "Deep phase travel");
                fleet.getStats().getDetectedRangeMod().modifyMult(FX_ID, NPC_STEALTH_MULT, "Deep phase emissions");
            } catch (Throwable t) {
                LOG.error("BANSHEE: spawn listener failed", t);
            }
        }
    }


    @Override
    public void beforeGameSave() {
        LOG.info("BANSHEE: [plugin] beforeGameSave");
    }


    @Override
    public void afterGameSave() {
        LOG.info("BANSHEE: [plugin] afterGameSave");
    }
}