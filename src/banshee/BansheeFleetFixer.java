// package banshee;

// import com.fs.starfarer.api.EveryFrameScript;
// import com.fs.starfarer.api.Global;
// import com.fs.starfarer.api.campaign.CampaignFleetAPI;
// import com.fs.starfarer.api.campaign.LocationAPI;
// import com.fs.starfarer.api.combat.ShipVariantAPI;
// import com.fs.starfarer.api.fleet.FleetMemberAPI;
// import org.apache.log4j.Logger;

// public class BansheeFleetFixer implements EveryFrameScript {
//     private static final Logger LOG = Global.getLogger(BansheeFleetFixer.class);
//     static final String FLAG = "$banshee_fleet";
//     private float timer = 0f;

//     public boolean isDone() { return false; }
//     public boolean runWhilePaused() { return false; }

//     public void advance(float amount) {
//         try {
//             timer += amount;
//             if (timer < 1f) return;
//             timer = 0f;

//             LocationAPI loc = Global.getSector().getCurrentLocation();
//             if (loc == null) return;

//             for (CampaignFleetAPI f : loc.getFleets()) {
//                 if (f.isPlayerFleet()) continue;
//                 if (!f.getMemoryWithoutUpdate().getBoolean(FLAG)) continue;
//                 if (f.getFleetData() == null) continue;

//                 for (FleetMemberAPI m : f.getFleetData().getMembersListCopy()) {
//                     if (m.isFighterWing() || m.getVariant() == null) continue;
//                     if (BansheePlugin.HULL.equals(m.getHullId())) continue;

//                     ShipVariantAPI v = m.getVariant();
//                     boolean changed = false;
//                     if (v.getHullMods().contains(BansheePlugin.ADF_ID)) {
//                         v.removeMod(BansheePlugin.ADF_ID);
//                         v.removePermaMod(BansheePlugin.ADF_ID);
//                         changed = true;
//                     }
//                     if (!v.getHullMods().contains(BansheePlugin.INSULATED_ID)) {
//                         v.addPermaMod(BansheePlugin.INSULATED_ID);
//                         changed = true;
//                     }
//                     if (changed) {
//                         LOG.info("BANSHEE: re-applied engines to " + m.getShipName() + " in " + f.getName());
//                     }
//                 }
//             }
//         } catch (Throwable t) {
//             LOG.error("BANSHEE: fixer failed", t);
//         }
//     }
// }