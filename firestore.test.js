const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload() {
  return {
    emergencyFund: 5000,
    emergencyTarget: 10000,
    safeAssets: 15000,
    riskCapital: 5000,
    monthlyExpense: 1500,
    defaultRiskPercent: 1.0,
    minRiskReward: 1.5,
    largestAssetPercent: 20,
    currencyCode: "USD",
    themeModeName: "SYSTEM",
    dailyLossLimitPercent: 3.0,
    weeklyLossLimitPercent: 6.0,
    strictModeEnabled: true,
    activePortfolio: "همه",
    portfoliosCsv: "اصلی,کریپتو,طلا,تمرینی",
    onboardingCompleted: true,
    updatedAt: new Date(Date.now() - 1000),
  };
}

function validTradePayload() {
  return {
    localId: 1,
    symbol: "BTC/USDT",
    directionName: "LONG",
    modeName: "PAPER",
    entryPrice: 90000,
    stopLoss: 88000,
    takeProfit: 95000,
    positionValue: 2250,
    units: 0.025,
    riskAmount: 50,
    riskPercent: 1.0,
    leverage: 2,
    plannedRR: 2.5,
    emotionName: "CALM",
    checklistScore: 5,
    statusName: "OPEN",
    notes: "تست ژورنال",
    portfolioName: "کریپتو",
    createdAtMs: Date.now() - 2000,
    updatedAt: new Date(Date.now() - 1000),
  };
}

function validRulesPayload() {
  return {
    enabled: true,
    maxTradesPerDay: 3,
    maxLeverage: 5,
    maxRiskPercent: 1.5,
    tradingHoursEnabled: true,
    allowedStartHour: 9,
    allowedEndHour: 22,
    updatedAt: new Date(Date.now() - 1000),
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test("owner can write and read profile, trade, and rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/profile/main`).set(validProfilePayload()));
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/trades/trade_1`).set(validTradePayload()));
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/rules/main`).set(validRulesPayload()));

  await assertSucceeds(aliceDb.doc(`users/${ALICE}/profile/main`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE}/trades`).get());
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/rules/main`).get());
});

test("unauthenticated and cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(aliceDb.doc(`users/${ALICE}/profile/main`).set(validProfilePayload()));
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/trades/trade_1`).set(validTradePayload()));

  await assertFails(anonDb.doc(`users/${ALICE}/profile/main`).get());
  await assertFails(anonDb.doc(`users/${ALICE}/trades/trade_1`).set(validTradePayload()));
  await assertFails(bobDb.doc(`users/${ALICE}/profile/main`).get());
  await assertFails(bobDb.collection(`users/${ALICE}/trades`).get());
  await assertFails(bobDb.doc(`users/${ALICE}/trades/trade_1`).delete());
});

test("rejects ghost fields, invalid enums, future timestamps, and PIN leaks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();

  // Ghost / PIN secret field rejected on profile
  await assertFails(
    aliceDb.doc(`users/${ALICE}/profile/main`).set({
      ...validProfilePayload(),
      pinHashHex: "secret",
    })
  );

  // Invalid trade direction enum rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE}/trades/trade_2`).set({
      ...validTradePayload(),
      directionName: "INVALID",
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE}/rules/main`).set({
      ...validRulesPayload(),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Invalid leverage bound rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE}/rules/main`).set({
      ...validRulesPayload(),
      maxLeverage: 500,
    })
  );
});

test("only verified app owner can write subscription; regular user can only read own", async () => {
  const OWNER_UID = "owner_uid";
  const ownerEmail = "mohammadaminmavaddat1@gmail.com";
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: ownerEmail,
    email_verified: true,
  }).firestore();
  const unverifiedOwnerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: ownerEmail,
    email_verified: false,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const payload = {
    tierName: "PRO",
    active: true,
    source: "DIRECT_ACCOUNT",
    activatedEmail: "alice@example.com",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Non-owner cannot self-activate Pro
  await assertFails(aliceDb.doc(`users/${ALICE}/subscription/main`).set(payload));
  // Unverified owner email cannot activate Pro
  await assertFails(unverifiedOwnerDb.doc(`users/${ALICE}/subscription/main`).set(payload));
  // Verified owner can activate Pro directly on Alice's account
  await assertSucceeds(ownerDb.doc(`users/${ALICE}/subscription/main`).set(payload));
  // Alice can read her own entitlement; Bob cannot
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/subscription/main`).get());
  await assertFails(bobDb.doc(`users/${ALICE}/subscription/main`).get());
  // Owner cannot write invalid tierName
  await assertFails(
    ownerDb.doc(`users/${ALICE}/subscription/main`).set({
      ...payload,
      tierName: "FREE_HACK",
    })
  );
  // Owner can write expiresAtMs
  await assertSucceeds(
    ownerDb.doc(`users/${ALICE}/subscription/main`).set({
      ...payload,
      expiresAtMs: Date.now() + 30 * 24 * 60 * 60 * 1000,
    })
  );
});

test("activation_requests: user submits PENDING only; only verified owner lists/approves", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const reqPayload = {
    uid: ALICE,
    email: "alice@example.com",
    planDurationDays: 30,
    status: "PENDING",
    note: "درخواست فعال‌سازی ماهانه",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Alice cannot self-approve
  await assertFails(aliceDb.doc(`activation_requests/${ALICE}`).set({ ...reqPayload, status: "APPROVED" }));
  // Alice can submit PENDING for herself
  await assertSucceeds(aliceDb.doc(`activation_requests/${ALICE}`).set(reqPayload));
  // Alice cannot list all requests
  await assertFails(aliceDb.collection("activation_requests").get());
  // Bob cannot read Alice's request
  await assertFails(bobDb.doc(`activation_requests/${ALICE}`).get());
  // Verified owner can list and approve
  await assertSucceeds(ownerDb.collection("activation_requests").get());
  await assertSucceeds(
    ownerDb.doc(`activation_requests/${ALICE}`).set({ ...reqPayload, status: "APPROVED" })
  );
});

test("app_config: signed-in users can read; only verified owner writes valid HTTPS update info", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  const validConfig = {
    latestVersionCode: 2,
    minVersionCode: 1,
    latestVersionName: "1.1.0",
    message: "نسخه جدید ریسکو آماده دریافت است.",
    downloadUrl: "https://cafebazaar.ir/app/com.aistudio.capitalshield.vrkxqm",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Unauthenticated cannot read or write
  await assertFails(anonDb.doc("app_config/latest").get());
  // Regular user cannot write
  await assertFails(aliceDb.doc("app_config/latest").set(validConfig));
  // Owner cannot write insecure http:// URL
  await assertFails(
    ownerDb.doc("app_config/latest").set({ ...validConfig, downloadUrl: "http://example.com/app.apk" })
  );
  // Owner can publish valid update config
  await assertSucceeds(ownerDb.doc("app_config/latest").set(validConfig));
  // Signed-in user can read it, but cannot list collection
  await assertSucceeds(aliceDb.doc("app_config/latest").get());
  await assertFails(aliceDb.collection("app_config").get());
});

test("wallet balance: user can only read own; only verified owner can update", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const balancePayload = {
    balanceUsd: 250,
    balanceToman: 5000000,
    updatedAt: new Date(Date.now() - 1000),
  };

  // Alice cannot forge her own wallet balance
  await assertFails(aliceDb.doc(`users/${ALICE}/wallet/main`).set(balancePayload));
  // Verified owner can credit wallet balance
  await assertSucceeds(ownerDb.doc(`users/${ALICE}/wallet/main`).set(balancePayload));
  // Alice can read own balance; Bob cannot
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/wallet/main`).get());
  await assertFails(bobDb.doc(`users/${ALICE}/wallet/main`).get());
  // Negative balance rejected even for owner
  await assertFails(
    ownerDb.doc(`users/${ALICE}/wallet/main`).set({ ...balancePayload, balanceUsd: -5 })
  );
});

test("wallet_requests: user submits own PENDING only; only verified owner approves/mutates status", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const reqId = "wr_1700000001_abc";
  const reqPayload = {
    requestId: reqId,
    uid: ALICE,
    email: "alice@example.com",
    type: "DEPOSIT",
    currency: "TOMAN",
    amount: 2000000,
    trackingOrDestination: "1234567890",
    note: "واریز مستقیم به کیف پول ریسکو",
    status: "PENDING",
    ownerNote: "",
    createdAtMs: Date.now() - 2000,
    updatedAt: new Date(Date.now() - 1000),
  };

  // Alice cannot self-approve
  await assertFails(
    aliceDb.doc(`wallet_requests/${reqId}`).set({ ...reqPayload, status: "APPROVED" })
  );
  // Alice cannot submit for Bob
  await assertFails(
    aliceDb.doc(`wallet_requests/${reqId}`).set({ ...reqPayload, uid: BOB })
  );
  // Alice can submit PENDING for herself
  await assertSucceeds(aliceDb.doc(`wallet_requests/${reqId}`).set(reqPayload));
  // Alice can read own request and query her own list
  await assertSucceeds(aliceDb.doc(`wallet_requests/${reqId}`).get());
  await assertSucceeds(aliceDb.collection("wallet_requests").where("uid", "==", ALICE).get());
  // Bob cannot read Alice's request or list all requests
  await assertFails(bobDb.doc(`wallet_requests/${reqId}`).get());
  await assertFails(bobDb.collection("wallet_requests").get());
  // Alice cannot update status after creation
  await assertFails(
    aliceDb.doc(`wallet_requests/${reqId}`).update({ status: "APPROVED" })
  );
  // Verified owner cannot tamper with amount when approving
  await assertFails(
    ownerDb.doc(`wallet_requests/${reqId}`).update({ amount: 9999999, status: "APPROVED" })
  );
  // Verified owner can list and approve cleanly
  await assertSucceeds(ownerDb.collection("wallet_requests").get());
  await assertSucceeds(
    ownerDb.doc(`wallet_requests/${reqId}`).update({
      status: "APPROVED",
      ownerNote: "تأیید واریز",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("private server markets: signed-in users can read; only verified owner writes", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  const btcPayload = {
    symbol: "BTC",
    nameFa: "بیت‌کوین (سرور اختصاصی)",
    priceUsd: 92000,
    active: true,
    updatedAt: new Date(Date.now() - 1000),
  };

  await assertFails(anonDb.collection("server_markets").get());
  await assertFails(aliceDb.doc("server_markets/BTC").set(btcPayload));
  await assertSucceeds(ownerDb.doc("server_markets/BTC").set(btcPayload));
  await assertSucceeds(aliceDb.collection("server_markets").get());
});

test("private server orders: user opens own and closes to PENDING_SETTLEMENT; only owner settles", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const orderId = "SRV-123456-7890";
  const orderPayload = {
    orderId,
    uid: ALICE,
    email: "alice@example.com",
    symbol: "BTC",
    side: "BUY",
    quantity: 0.01,
    entryPrice: 92000,
    exitPrice: 0,
    stopLoss: 90000,
    takeProfit: 96000,
    pnlUsd: 0,
    status: "OPEN",
    createdAtMs: Date.now() - 2000,
    closedAtMs: 0,
    updatedAt: new Date(Date.now() - 1000),
  };

  // Alice cannot open already-settled order
  await assertFails(
    aliceDb.doc(`server_orders/${orderId}`).set({ ...orderPayload, status: "SETTLED" })
  );
  // Alice opens her own OPEN order
  await assertSucceeds(aliceDb.doc(`server_orders/${orderId}`).set(orderPayload));
  // Bob cannot read Alice's order
  await assertFails(bobDb.doc(`server_orders/${orderId}`).get());
  // Alice can query her own orders
  await assertSucceeds(aliceDb.collection("server_orders").where("uid", "==", ALICE).get());
  // Alice cannot self-settle
  await assertFails(
    aliceDb.doc(`server_orders/${orderId}`).update({
      status: "SETTLED",
      exitPrice: 95000,
      pnlUsd: 30,
      closedAtMs: Date.now() - 500,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Alice can close to PENDING_SETTLEMENT
  await assertSucceeds(
    aliceDb.doc(`server_orders/${orderId}`).update({
      status: "PENDING_SETTLEMENT",
      exitPrice: 95000,
      pnlUsd: 30,
      closedAtMs: Date.now() - 500,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Owner can list all and mark SETTLED
  await assertSucceeds(ownerDb.collection("server_orders").get());
  await assertSucceeds(
    ownerDb.doc(`server_orders/${orderId}`).update({
      status: "SETTLED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("wallet_config allows signed-in read and owner-only write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();

  const validConfig = {
    bnbBep20Address: "0x1234567890abcdef1234567890abcdef12345678",
    usdtBep20Address: "0x1234567890abcdef1234567890abcdef12345678",
    usdtTrc20Address: "TExampleAddress1234567890123456789",
    btcAddress: "bc1qexampleaddress1234567890123456789",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Alice cannot write crypto deposit addresses
  await assertFails(aliceDb.doc("wallet_config/crypto").set(validConfig));
  // Owner can write
  await assertSucceeds(ownerDb.doc("wallet_config/crypto").set(validConfig));
  // Signed-in Alice can read
  await assertSucceeds(aliceDb.doc("wallet_config/crypto").get());
  // Nobody can list wallet_config
  await assertFails(aliceDb.collection("wallet_config").get());
});

test("kyc_requests: private self-PENDING only; only verified owner lists/approves", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const fakeImg = "A".repeat(200);
  const kycPayload = {
    uid: ALICE,
    email: "alice@example.com",
    fullName: "علی رضایی",
    nationalCode: "0012345678",
    idCardImageBase64: fakeImg,
    selfieImageBase64: fakeImg,
    status: "PENDING",
    ownerNote: "",
    submittedAtMs: Date.now() - 2000,
    updatedAt: new Date(Date.now() - 1000),
  };

  // Alice cannot self-approve
  await assertFails(aliceDb.doc(`kyc_requests/${ALICE}`).set({ ...kycPayload, status: "APPROVED" }));
  // Alice cannot submit with invalid national code length
  await assertFails(aliceDb.doc(`kyc_requests/${ALICE}`).set({ ...kycPayload, nationalCode: "123" }));
  // Alice can submit valid PENDING KYC
  await assertSucceeds(aliceDb.doc(`kyc_requests/${ALICE}`).set(kycPayload));
  // Alice can read own, Bob cannot read or list
  await assertSucceeds(aliceDb.doc(`kyc_requests/${ALICE}`).get());
  await assertFails(bobDb.doc(`kyc_requests/${ALICE}`).get());
  await assertFails(bobDb.collection("kyc_requests").get());
  await assertFails(aliceDb.collection("kyc_requests").get());
  // Owner can list and approve via update()
  await assertSucceeds(ownerDb.collection("kyc_requests").get());
  await assertSucceeds(
    ownerDb.doc(`kyc_requests/${ALICE}`).update({
      status: "APPROVED",
      ownerNote: "تأیید مدارک",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Alice cannot self-approve after owner review
  await assertFails(
    aliceDb.doc(`kyc_requests/${ALICE}`).update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("bank_accounts: private self-PENDING only; only verified owner lists/approves", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "mohammadaminmavaddat1@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const bankPayload = {
    uid: ALICE,
    email: "alice@example.com",
    bankName: "بلوبانک",
    cardHolderName: "علی رضایی",
    cardNumber: "6219861831799241",
    shebaNumber: "IR120560611828005471234567",
    status: "PENDING",
    ownerNote: "",
    submittedAtMs: Date.now() - 2000,
    updatedAt: new Date(Date.now() - 1000),
  };

  // Alice cannot self-approve or write invalid card/sheba
  await assertFails(aliceDb.doc(`bank_accounts/${ALICE}`).set({ ...bankPayload, status: "APPROVED" }));
  await assertFails(aliceDb.doc(`bank_accounts/${ALICE}`).set({ ...bankPayload, cardNumber: "1234" }));
  await assertFails(aliceDb.doc(`bank_accounts/${ALICE}`).set({ ...bankPayload, shebaNumber: "12345" }));
  // Alice can submit valid PENDING bank account
  await assertSucceeds(aliceDb.doc(`bank_accounts/${ALICE}`).set(bankPayload));
  // Privacy checks
  await assertSucceeds(aliceDb.doc(`bank_accounts/${ALICE}`).get());
  await assertFails(bobDb.doc(`bank_accounts/${ALICE}`).get());
  await assertFails(bobDb.collection("bank_accounts").get());
  // Owner can list and approve
  await assertSucceeds(ownerDb.collection("bank_accounts").get());
  await assertSucceeds(
    ownerDb.doc(`bank_accounts/${ALICE}`).update({
      status: "APPROVED",
      ownerNote: "تأیید حساب بانکی",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
