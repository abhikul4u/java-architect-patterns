package io.github.abhikul4u.patterns.undo.ledger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The rules. {@link #apply} checks a command completely before changing anything, so a
 * rejected command leaves the books exactly as they were. It returns the side effects the
 * caller must carry out; the same function is used live and during replay, where the effects
 * are ignored.
 */
public final class Ledger {

    private Ledger() {}

    public static List<Effect> apply(Books books, Command command) {
        if (books.applied.containsKey(command.commandId())) {
            throw new CommandRejected("command already applied: " + command.commandId());
        }
        List<Effect> effects;
        try {
            effects = rules(books, command);
        } catch (ArithmeticException e) {
            // An amount so large that a balance would overflow: refused, and nothing has changed,
            // because every addition is computed before anything is stored.
            throw new CommandRejected("amount overflow");
        }
        books.applied.put(command.commandId(), command);
        return effects;
    }

    private static List<Effect> rules(Books books, Command command) {
        return switch (command) {
            case Command.Credit c -> {
                credit(books, c.merchantId(), c.paise());
                yield List.of();
            }
            case Command.Debit d -> {
                requireAvailable(books, d.merchantId(), d.paise());
                credit(books, d.merchantId(), -d.paise());
                yield List.of(new Effect.PayoutRequested(d.commandId(), d.merchantId(), d.paise()));
            }
            case Command.PlaceHold h -> {
                // A hold id is used once per merchant, so a release can always be traced to its hold.
                if (books.holdsPlaced.containsKey(holdKey(h.merchantId(), h.holdId()))) {
                    throw new CommandRejected("hold id already used: " + h.holdId());
                }
                placeHold(books, h.merchantId(), h.holdId(), h.paise());
                books.holdsPlaced.put(holdKey(h.merchantId(), h.holdId()), h.paise());
                yield List.of();
            }
            case Command.ReleaseHold r -> {
                releaseHold(books, r.merchantId(), r.holdId());
                yield List.of();
            }
            case Command.Reverse r -> reverse(books, r);
        };
    }

    private static List<Effect> reverse(Books books, Command.Reverse r) {
        Command original = books.applied.get(r.reversesCommandId());
        if (original == null) throw new CommandRejected("nothing to reverse: " + r.reversesCommandId());
        if (!original.merchantId().equals(r.merchantId())) throw new CommandRejected("command belongs to another merchant");
        if (original instanceof Command.Reverse) throw new CommandRejected("a reversal is not reversed; issue a new command instead");
        if (books.reversed.contains(original.commandId())) throw new CommandRejected("already reversed: " + original.commandId());
        switch (original) {
            case Command.Credit c -> {
                requireAvailable(books, c.merchantId(), c.paise());
                credit(books, c.merchantId(), -c.paise());
            }
            case Command.Debit d -> credit(books, d.merchantId(), d.paise()); // the payout came back
            case Command.PlaceHold h -> releaseHold(books, h.merchantId(), h.holdId());
            case Command.ReleaseHold rh -> {
                // The amount comes from the hold that was released: hold ids are never reused.
                long paise = books.holdsPlaced.get(holdKey(rh.merchantId(), rh.holdId()));
                placeHold(books, rh.merchantId(), rh.holdId(), paise);
            }
            case Command.Reverse ignored -> throw new IllegalStateException("unreachable");
        }
        books.reversed.add(original.commandId());
        return List.of();
    }

    private static String holdKey(String merchantId, String holdId) {
        return merchantId + ":" + holdId;
    }

    private static void credit(Books books, String merchantId, long paise) {
        long balance = books.balances.getOrDefault(merchantId, 0L);
        books.balances.put(merchantId, Math.addExact(balance, paise));
    }

    private static void requireAvailable(Books books, String merchantId, long paise) {
        if (books.account(merchantId).availablePaise() < paise) throw new CommandRejected("insufficient available funds");
    }

    private static void placeHold(Books books, String merchantId, String holdId, long paise) {
        Map<String, Long> current = books.holds.getOrDefault(merchantId, Map.of());
        if (current.containsKey(holdId)) throw new CommandRejected("hold already exists: " + holdId);
        requireAvailable(books, merchantId, paise);
        Map<String, Long> updated = new HashMap<>(current);
        updated.put(holdId, paise);
        books.holds.put(merchantId, updated);
    }

    private static void releaseHold(Books books, String merchantId, String holdId) {
        Map<String, Long> current = books.holds.getOrDefault(merchantId, Map.of());
        if (!current.containsKey(holdId)) throw new CommandRejected("no such hold: " + holdId);
        Map<String, Long> updated = new HashMap<>(current);
        updated.remove(holdId);
        if (updated.isEmpty()) books.holds.remove(merchantId);
        else books.holds.put(merchantId, updated);
    }
}
