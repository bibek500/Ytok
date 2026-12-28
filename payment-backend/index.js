const crypto = require("crypto");
const express = require("express");
const { onRequest } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");
const { RtcTokenBuilder, RtcRole } = require("agora-token");

admin.initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-ytok-383b5dc5-0b48-422c-814c-8c1ba31c71c5";

const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

const app = express();
app.use(express.json());

const ESEWA_ENV = (process.env.ESEWA_ENV || "SANDBOX").toUpperCase();
const ESEWA_PRODUCT_CODE = process.env.ESEWA_PRODUCT_CODE || "EPAYTEST";
const ESEWA_SECRET_KEY = process.env.ESEWA_SECRET_KEY || "";
const KHALTI_SECRET_KEY = process.env.KHALTI_SECRET_KEY || "";
const KHALTI_BASE_URL =
  ESEWA_ENV === "LIVE"
    ? "https://khalti.com/api/v2"
    : "https://dev.khalti.com/api/v2";
const ESEWA_FORM_URL =
  ESEWA_ENV === "LIVE"
    ? "https://epay.esewa.com.np/api/epay/main/v2/form"
    : "https://rc-epay.esewa.com.np/api/epay/main/v2/form";
const PUBLIC_CALLBACK_BASE = process.env.PUBLIC_CALLBACK_BASE || "";

const AGORA_APP_ID = process.env.AGORA_APP_ID || "";
const AGORA_APP_CERTIFICATE = process.env.AGORA_APP_CERTIFICATE || "";

function signEsewaMessage(totalAmount, transactionUuid, productCode) {
  const message = `total_amount=${totalAmount},transaction_uuid=${transactionUuid},product_code=${productCode}`;
  return crypto
    .createHmac("sha256", ESEWA_SECRET_KEY)
    .update(message)
    .digest("base64");
}

async function creditCoinsAtomically(userId, coins, amountNpr, gateway, refId) {
  const walletRef = db.collection("wallets").doc(userId);
  const receiptRef = db.collection("transactions").doc(`verified_${refId}`);

  await db.runTransaction(async (tx) => {
    const existing = await tx.get(receiptRef);
    if (existing.exists) return; // Idempotency guard

    const walletSnap = await tx.get(walletRef);
    const currentCoins = walletSnap.exists ? walletSnap.get("coinBalance") || 0 : 0;

    tx.set(
      walletRef,
      {
        coinBalance: currentCoins + Number(coins),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.set(receiptRef, {
      userId,
      type: "COIN_PURCHASE_REQUEST",
      amountNpr: Number(amountNpr),
      coins: Number(coins),
      currency: "NPR",
      title: `${coins} Ytok Coins (${gateway})`,
      subtitle: `Verified by payment server • Ref ${refId}`,
      status: "COMPLETED",
      referenceId: refId,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });
}

// --- eSewa ePay v2 Initiate (returns signed auto-submit page URL) ---
app.post("/payments/esewa/initiate", async (req, res) => {
  if (!ESEWA_SECRET_KEY) {
    return res.status(500).json({ error: "ESEWA_SECRET_KEY not configured on server." });
  }
  const { transactionUuid, userId, coins, amountNpr } = req.body || {};
  if (!transactionUuid || !userId || !amountNpr || !coins) {
    return res.status(400).json({ error: "Missing required order parameters." });
  }
  const totalAmount = String(Number(amountNpr));
  const signature = signEsewaMessage(totalAmount, transactionUuid, ESEWA_PRODUCT_CODE);

  await db.collection("payment_intents").doc(transactionUuid).set({
    userId,
    coins: Number(coins),
    amountNpr: Number(amountNpr),
    gateway: "ESEWA",
    status: "INITIATED",
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  const redirectParams = new URLSearchParams({
    amount: totalAmount,
    tax_amount: "0",
    total_amount: totalAmount,
    transaction_uuid: transactionUuid,
    product_code: ESEWA_PRODUCT_CODE,
    product_service_charge: "0",
    product_delivery_charge: "0",
    success_url: `${PUBLIC_CALLBACK_BASE}/payments/esewa/callback`,
    failure_url: `${PUBLIC_CALLBACK_BASE}/payments/esewa/failed`,
    signed_field_names: "total_amount,transaction_uuid,product_code",
    signature,
  });

  return res.json({
    checkoutUrl: `${ESEWA_FORM_URL}?${redirectParams.toString()}`,
    formAction: ESEWA_FORM_URL,
  });
});

// --- eSewa ePay v2 Callback Verification ---
app.get("/payments/esewa/callback", async (req, res) => {
  try {
    const rawData = req.query.data;
    if (!rawData) return res.status(400).send("Missing eSewa callback payload.");
    const decoded = JSON.parse(Buffer.from(String(rawData), "base64").toString("utf8"));
    const { transaction_uuid, total_amount, status, signature } = decoded;
    const expected = signEsewaMessage(
      String(total_amount).replace(/,/g, ""),
      transaction_uuid,
      ESEWA_PRODUCT_CODE
    );
    if (status !== "COMPLETE" || signature !== expected) {
      return res.status(400).send("Payment verification failed.");
    }
    const intentSnap = await db.collection("payment_intents").doc(transaction_uuid).get();
    if (!intentSnap.exists) return res.status(404).send("Order not found.");
    const intent = intentSnap.data();
    await creditCoinsAtomically(
      intent.userId,
      intent.coins,
      intent.amountNpr,
      "eSewa",
      transaction_uuid
    );
    return res.send("eSewa payment verified! You can return to the Ytok app.");
  } catch (err) {
    console.error("eSewa callback error", err);
    return res.status(500).send("Internal verification error.");
  }
});

// --- Khalti KPG-2 Initiate ---
app.post("/payments/khalti/initiate", async (req, res) => {
  if (!KHALTI_SECRET_KEY) {
    return res.status(500).json({ error: "KHALTI_SECRET_KEY not configured on server." });
  }
  const { transactionUuid, userId, coins, amountNpr, amountPaisa } = req.body || {};
  if (!transactionUuid || !userId || !amountPaisa || !coins) {
    return res.status(400).json({ error: "Missing required Khalti parameters." });
  }

  await db.collection("payment_intents").doc(transactionUuid).set({
    userId,
    coins: Number(coins),
    amountNpr: Number(amountNpr),
    gateway: "KHALTI",
    status: "INITIATED",
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  const resp = await fetch(`${KHALTI_BASE_URL}/epayment/initiate/`, {
    method: "POST",
    headers: {
      Authorization: `Key ${KHALTI_SECRET_KEY}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      return_url: `${PUBLIC_CALLBACK_BASE}/payments/khalti/callback`,
      website_url: PUBLIC_CALLBACK_BASE || "https://ytok.social",
      amount: Number(amountPaisa),
      purchase_order_id: transactionUuid,
      purchase_order_name: `${coins} Ytok Coins`,
    }),
  });
  const data = await resp.json();
  if (!resp.ok || !data.payment_url) {
    return res.status(resp.status || 500).json(data);
  }
  return res.json({ payment_url: data.payment_url, pidx: data.pidx });
});

// --- Khalti KPG-2 Lookup Verification ---
app.get("/payments/khalti/callback", async (req, res) => {
  try {
    const pidx = req.query.pidx;
    const purchaseOrderId = req.query.purchase_order_id;
    if (!pidx || !purchaseOrderId) return res.status(400).send("Missing Khalti callback params.");

    const resp = await fetch(`${KHALTI_BASE_URL}/epayment/lookup/`, {
      method: "POST",
      headers: {
        Authorization: `Key ${KHALTI_SECRET_KEY}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ pidx: String(pidx) }),
    });
    const lookup = await resp.json();
    if (lookup.status !== "Completed") {
      return res.status(400).send(`Payment status: ${lookup.status || "not completed"}`);
    }
    const intentSnap = await db.collection("payment_intents").doc(String(purchaseOrderId)).get();
    if (!intentSnap.exists) return res.status(404).send("Order not found.");
    const intent = intentSnap.data();
    await creditCoinsAtomically(
      intent.userId,
      intent.coins,
      intent.amountNpr,
      "Khalti",
      String(purchaseOrderId)
    );
    return res.send("Khalti payment verified! You can return to the Ytok app.");
  } catch (err) {
    console.error("Khalti callback error", err);
    return res.status(500).send("Internal verification error.");
  }
});

// --- Agora RTC Token Server ---
app.post("/agora/token", (req, res) => {
  if (!AGORA_APP_ID || !AGORA_APP_CERTIFICATE) {
    return res.status(500).json({ error: "AGORA_APP_ID / AGORA_APP_CERTIFICATE missing on server." });
  }
  const { channelName, role } = req.body || {};
  if (!channelName) return res.status(400).json({ error: "channelName required." });

  const rtcRole = role === "publisher" ? RtcRole.PUBLISHER : RtcRole.SUBSCRIBER;
  const tokenExpireSec = 3600;
  const privilegeExpireSec = 3600;
  const expireAt = Math.floor(Date.now() / 1000) + tokenExpireSec;
  const token = RtcTokenBuilder.buildTokenWithUid(
    AGORA_APP_ID,
    AGORA_APP_CERTIFICATE,
    String(channelName),
    0,
    rtcRole,
    tokenExpireSec,
    privilegeExpireSec
  );
  return res.json({ token, channelName, expireAt });
});

exports.ytokBackend = onRequest({ region: "asia-south1" }, app);
