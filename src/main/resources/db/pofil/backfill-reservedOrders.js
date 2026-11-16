/**
 * Backfill script for pflProducts.reservedOrders field.
 *
 * For every non-CANCELLED order, adds the orderNumber to reservedOrders
 * of its items' products — but only where the product is still associated
 * with that order (stock > 0 meaning still reserved, or soldOrderNumber matches).
 *
 * Run once with mongosh after deploying the Part A code change:
 *   mongosh "mongodb+srv://..." --file backfill-reservedOrders.js
 *
 * SAFE TO RE-RUN: uses $addToSet so duplicates are never introduced.
 * Does NOT modify orders or other collections.
 */

const db = db.getSiblingDB("antik-spomysl");

const orders = db.pflOrders.find({ status: { $ne: "CANCELLED" } });

let updated = 0;
let skipped = 0;

orders.forEach(order => {
    if (!order.items || order.items.length === 0) return;
    order.items.forEach(item => {
        if (!item.pofilId) return;
        const result = db.pflProducts.updateOne(
            {
                pofilId: item.pofilId,
                $or: [
                    { stock: { $gt: 0 } },
                    { soldOrderNumber: order.orderNumber }
                ]
            },
            { $addToSet: { reservedOrders: order.orderNumber } }
        );
        if (result.modifiedCount > 0) {
            updated++;
        } else {
            skipped++;
        }
    });
});

print(`backfill-reservedOrders: updated=${updated}, skipped=${skipped}`);
