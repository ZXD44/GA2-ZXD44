package ga2.server;

import ga2.data.*;
import ga2.data.net.*;
import ga2.stage.*;
import kotori.util.ServerTime;

/** Local prices and awards come from fs.ga2. No external payment service. */
final class ShopTransactions {
    private static void charge(UserItems items, int money, int price) throws AmpedException {
        if (price <= 0 || (money != 0 && money != 1))
            throw new AmpedException(AmpedException.ERR_SHOP_NOITEM);
        if (price > (money == 0 ? items.getGameMoney() : items.getRealMoney()))
            throw new AmpedException(AmpedException.ERR_SHOP_LESSMONEY);
        if (money == 0) items.addGameMoney(-price);
        else items.addRealMoney(-price);
    }

    static Object apply(UserData user, UserItems items, int cmd, Object arg) throws AmpedException {
        if (!(arg instanceof Object[] args) || args.length != 2 || !(args[0] instanceof Number version))
            throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        ga2.setting.FluidSetting fs = ga2.setting.FluidSetting.getSetting();
        if (cmd == 120 && args[1] instanceof int[] order && order.length >= 2 && order.length <= 201) {
            var gs = ga2.setting.GameSetting.getSetting();
            long expected = gs.shoplineupenabled ? gs.shoplineup.getVersion() : fs.updateTime_shop;
            if (version.longValue() != expected) throw new AmpedException(AmpedException.ERR_SHOP_DIFFERENTVERSION);
            if (order.length % 2 != 0 && order[order.length - 1] > 0)
                throw new AmpedException(AmpedException.ERR_SHOP_NOITEM);
            for (int i = 0; i + 1 < order.length; i += 2) {
                ShopData.Item product = fs.shop.getItem(order[i]);
                if (product == null || product.kind == 10 || product.kind > 18 || product.usableDays > 0 ||
                        product.isPrivately() || product.isConcurrentItem() || product.isAddPriceItem())
                    throw new AmpedException(AmpedException.ERR_SHOP_NOITEM);
                int n = UserItems.hasNumber(product.kind) ? order[i + 1] : product.num;
                if (n < 0 || n != product.num || product.getState(items, user.info.getRank(true).idx, null, false) != 0)
                    throw new AmpedException(AmpedException.ERR_SHOP_ALREAYOWN);
                charge(items, product.getMoneyType(), product.getPrice());
                items.addItem(new UserItems.Item(product.kind, product.id, n));
            }
            return items;
        }
        if (cmd == 124 && args[1] instanceof BuyGachaInfo request) {
            if (version.longValue() != fs.updateTime_gacha)
                throw new AmpedException(AmpedException.ERR_GACHA_DIFFERENTVERSION);
            int id = request.gachaid;
            boolean free = request.buytype == BuyGachaInfo.TYPE_FREE;
            if (id < 0 || id >= fs.gacha.length || fs.gacha[id] == null || request.couponid > 0 ||
                    (!free && (request.buytype < 0 || request.buytype > 1)) ||
                    fs.gacha[id].variation() || fs.gacha[id].prizetype == 1)
                throw new AmpedException(AmpedException.ERR_SHOP_NOITEM);
            GachaData machine = fs.gacha[id].make(id);
            int draws = request.buytype == 1 ? machine.maxplaynum : 1;
            if (draws < 1 || draws > 20) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
            if (free) {
                if (!machine.isFree(user)) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
            } else charge(items, machine.moneytype, draws == 1 ? machine.price1 : machine.price5);
            long now = ServerTime.getTime();
            int[][] results = new int[draws][];
            for (int i = 0; i < draws; i++) {
                int[] choice = machine.performGacha(items, now);
                if (choice == null || choice[0] < 0) throw new AmpedException(AmpedException.ERR_SHOP_FULLITEMS);
                GachaData.Item prize = machine.getItem(choice[0], choice[1]);
                if (!GachaData.isGachaGetable(items, prize, now, false))
                    throw new AmpedException(AmpedException.ERR_SHOP_FULLITEMS);
                items.addItem(new UserItems.Item(prize));
                results[i] = choice;
            }
            if (free) {
                int stamp = machine.useFree(user);
                if (stamp < 0) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
                return new Object[]{results, now, items, stamp};
            }
            return new Object[]{results, now, items};
        }
        throw new AmpedException(AmpedException.ERR_INVALID_DATA);
    }
}
