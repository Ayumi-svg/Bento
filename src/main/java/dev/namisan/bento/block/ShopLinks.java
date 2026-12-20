package dev.namisan.bento.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Explicit assignments are position based and stay reserved while the till is unloaded. */
public final class ShopLinks {
    private static final String SELECTION="bento:link_target";
    private ShopLinks() {}

    public static boolean within(RegisterBlockEntity r, BlockPos p) {
        BlockPos q=r.getBlockPos();
        return Math.abs(q.getX()-p.getX())<=r.range && Math.abs(q.getZ()-p.getZ())<=r.range
            && Math.abs(q.getY()-p.getY())<=4;
    }

    public static RegisterBlockEntity resolve(ServerLevel level, ShelfBlockEntity shelf) {
        BlockPos p=shelf.getBlockPos(), link=shelf.linkedTill;
        if(link!=null) {
            if(!level.isLoaded(link)) return null;
            if(level.getBlockEntity(link) instanceof RegisterBlockEntity r) return within(r,p)?r:null;
            shelf.link(null);
        }
        RegisterBlockEntity best=null;
        double distance=Double.MAX_VALUE;
        int radius=RegisterBlockEntity.RANGE;
        for(int x=(p.getX()-radius)>>4;x<=((p.getX()+radius)>>4);x++)
            for(int z=(p.getZ()-radius)>>4;z<=((p.getZ()+radius)>>4);z++) {
                var chunk=level.getChunkSource().getChunkNow(x,z);
                if(chunk==null) continue;
                for(var be:chunk.getBlockEntities().values()) {
                    if(!(be instanceof RegisterBlockEntity r) || r.isRemoved() || !within(r,p)) continue;
                    double d=p.distSqr(r.getBlockPos());
                    if(best==null || d<distance || (d==distance && r.getBlockPos().compareTo(best.getBlockPos())<0)) {
                        best=r;
                        distance=d;
                    }
                }
            }
        return best;
    }

    public static String use(ServerPlayer player, BlockPos pos) {
        var level=player.serverLevel();
        var data=player.getPersistentData();
        var be=level.getBlockEntity(pos);
        if(be instanceof RegisterBlockEntity r) {
            if(!r.isOwner(player)) return "Only the shop owner can assign shelves.";
            var target=new net.minecraft.nbt.CompoundTag();
            target.putString("World",level.dimension().location().toString());
            target.putLong("Pos",pos.asLong());
            target.putLong("Until",level.getGameTime()+1200);
            data.put(SELECTION,target);
            return "Selected "+r.displayName()+". Sneak-use a shelf within 60 seconds.";
        }
        if(!(be instanceof ShelfBlockEntity shelf)) {
            data.remove(SELECTION);
            return "Selection cleared.";
        }
        var old=resolve(level,shelf);
        if(shelf.linkedTill!=null && old==null) return "Load the linked register first.";
        if(old!=null && !old.isOwner(player)) return "Only the current shop owner can reassign this shelf.";
        var target=data.getCompound(SELECTION);
        if(!level.dimension().location().toString().equals(target.getString("World"))
            || target.getLong("Until")<level.getGameTime()) {
            return old==null?"No shop nearby. Select a register first.":
                (shelf.linkedTill==null?"Auto: ":"Linked: ")+old.displayName()+" at "+old.getBlockPos().toShortString();
        }
        BlockPos link=BlockPos.of(target.getLong("Pos"));
        if(!level.isLoaded(link) || !(level.getBlockEntity(link) instanceof RegisterBlockEntity r)
            || !r.isOwner(player)) return "Select your register again.";
        if(!within(r,pos)) return "Out of range. Stay within 12 blocks and 4 in height.";
        data.remove(SELECTION);
        boolean reset=link.equals(shelf.linkedTill);
        shelf.link(reset?null:link);
        if(old!=null) old.scan(level);
        if(old!=r) r.scan(level);
        return reset?"Nearest register restored.":"Shelf linked to "+r.displayName();
    }
}
