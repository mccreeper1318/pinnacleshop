# PinnacleShop

A simple protected sign shop plugin for PaperMC 26.2.

## Create a shop

1. Place an empty chest, double chest, trapped chest, or barrel.
2. Place a sign attached to it or on top of it.
3. Type this on the first line:

```text
[shop]
```

The sign will become an unfinished protected shop owned by the player who made it.

## Configure a shop

Right-click the shop sign and click **Setup Shop**.

The setup flow is menu based:

1. Choose the item to sell.
2. Choose the sell quantity.
3. Choose the price item.
4. Choose the price quantity.
5. Click **Done**.

The item menus exclude admin/unobtainable items such as bedrock, barriers, command blocks, structure blocks, debug sticks, spawners, and similar items.

Quantities are based on the selected item's stack size. The setup menu lets you pick every whole number from 1 up to that item's max stack size.

- Normal stackable items: 1 through 64
- 16-stack items: 1 through 16
- Unstackable items: 1

## Owner controls

After setup, right-click the shop sign.

- Green pane: open stock inventory
- Red pane: collect payments

The stock inventory only accepts the item being sold.

## Buyer controls

Buyers right-click the shop sign.

- Green pane: buy the item
- Red pane: close the menu

A purchase only completes if:

- The buyer has enough payment items
- The shop has enough stock
- The buyer has enough inventory space

If the buyer does not have enough room, the menu closes and the buyer gets a chat message.

## Removing a shop

Only the owner can break the shop sign.

The chest/barrel cannot be opened, broken, exploded, burned, moved by pistons, or accessed by hoppers while protected by a shop.


## Version

1.1.2


## 1.1.2 Change

Quantity setup now allows every amount from 1 up to the selected item's max stack size instead of only preset amounts.


## 1.1.1 Fix

Single-chest shops now protect both halves if a connected double chest is created later. Non-owners cannot attach a chest to another player's shop chest.
