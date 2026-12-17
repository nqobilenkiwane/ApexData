import LogoDark from './LogoDark';

const CONFIG = {
  // Replace with your Paystack / Yoco payment link once live
  checkoutUrl: 'https://paystack.shop/pay/apexdata-founding',
  // Replace with your Free WhatsApp group invite link
  freeWhatsappUrl: 'https://chat.whatsapp.com/KMKDXbe5204ID6SC3UzHrd',
  // Optional: paste a YouTube embed URL here (e.g., 'https://www.youtube.com/embed/YOUR_VIDEO_ID')
  walkthroughVideoUrl: '',
  socials: {
    youtube: 'https://www.youtube.com/@TheUniversityOfForex',
    tiktok: 'https://www.tiktok.com/@theuniversityofforex',
    instagram: 'https://www.instagram.com/universityofforex.official',
    x: 'https://x.com/TheUniOfForex'
  }
};

const SAMPLE_RANKINGS = [
  { rank: '#1', symbol: 'NAS100', name: 'Nasdaq 100', bias: 'BULLISH', score: '+5', color: '#00ff88' },
  { rank: '#2', symbol: 'US30', name: 'Dow Jones', bias: 'BULLISH', score: '+5', color: '#00ff88' },
  { rank: '#3', symbol: 'DXY', name: 'US Dollar', bias: 'BULLISH', score: '+5', color: '#00ff88' },
  { rank: '#4', symbol: 'RUT', name: 'Russell 2000', bias: 'NEUTRAL', score: '+2', color: '#888888' },
  { rank: '#5', symbol: 'SPX', name: 'S&P 500', bias: 'NEUTRAL', score: '-1', color: '#888888' },
  { rank: '#6', symbol: 'XAUUSD', name: 'Gold', bias: 'NEUTRAL', score: '-3', color: '#888888' },
  { rank: '#7', symbol: 'XAGUSD', name: 'Silver', bias: 'NEUTRAL', score: '-3', color: '#888888' }
];

function LandingPage({ onMemberLogin }) {
  const handleCheckoutClick = (e) => {
    if (CONFIG.checkoutUrl === '#pricing') {
      e.preventDefault();
      document.getElementById('pricing')?.scrollIntoView({ behavior: 'smooth' });
    }
  };

  return (
    <div style={styles.page}>
      {/* TOP NAVIGATION */}
      <nav style={styles.navbar}>
        <div style={styles.navInner}>
          <div style={styles.brandGroup}>
            <span style={styles.brandText}>
              APEX<span style={{ color: '#2563EB' }}>DATA</span>
            </span>
            <span style={styles.brandTag}>BY THE UNIVERSITY OF FOREX</span>
          </div>

          <div style={styles.navActions}>
            <a href="#features" style={styles.navLink}>Features</a>
            <a href="#pricing" style={styles.navLink}>Access</a>
            <button onClick={onMemberLogin} style={styles.loginBtn}>
              Member Login
            </button>
          </div>
        </div>
      </nav>

      {/* HERO SECTION */}
      <section style={styles.heroSection}>
        <div style={styles.heroGlow} />
        <div style={styles.heroContainer}>
          <div style={styles.heroBadge}>INSTITUTIONAL MACRO & COT TERMINAL</div>
          <h1 style={styles.heroTitle}>
            Trade the Macro, <span style={{ color: '#2563EB' }}>Not the Noise.</span>
          </h1>
          <p style={styles.heroSubtitle}>
            Automated economic scoring, institutional COT positioning, Treasury yields, and composite directional bias across DXY, Gold, Silver, and US Indices—updated daily without touching a spreadsheet.
          </p>

          <div style={styles.heroCtaRow}>
            <a
              href={CONFIG.checkoutUrl}
              onClick={handleCheckoutClick}
              target={CONFIG.checkoutUrl.startsWith('http') ? '_blank' : undefined}
              rel="noreferrer"
              style={styles.primaryCta}
            >
              Claim Founding Access — R499 / Month
            </a>
            <a
              href={CONFIG.freeWhatsappUrl}
              target="_blank"
              rel="noreferrer"
              style={styles.secondaryCta}
            >
              Join Free WhatsApp Group
            </a>
          </div>

          {/* WALKTHROUGH VIDEO OR LIVE TERMINAL PREVIEW. */}
          <div style={styles.previewFrame}>
            <div style={styles.previewTopBar}>
              <div style={styles.windowDots}>
                <span style={{ ...styles.dot, backgroundColor: '#ff3366' }} />
                <span style={{ ...styles.dot, backgroundColor: '#f59e0b' }} />
                <span style={{ ...styles.dot, backgroundColor: '#00ff88' }} />
              </div>
              <span style={styles.previewUrl}>apexdata-dpr.pages.dev — Live Asset Rankings</span>
              <span style={styles.liveBadge}>● LIVE ENGINE</span>
            </div>

            {CONFIG.walkthroughVideoUrl ? (
              <div style={styles.videoWrapper}>
                <iframe
                  src={CONFIG.walkthroughVideoUrl}
                  title="ApexData Terminal Walkthrough"
                  style={styles.videoIframe}
                  allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                  allowFullScreen
                />
              </div>
            ) : (
              <div style={styles.mockTerminalBody}>
                <div style={styles.mockHeader}>
                  <span style={{ fontWeight: '800', letterSpacing: '1px' }}>ASSET RANKINGS</span>
                  <span style={{ color: '#71717A', fontSize: '0.8rem' }}>Sorted by Composite Macro Score</span>
                </div>
                {SAMPLE_RANKINGS.map((row) => (
                  <div key={row.symbol} style={styles.mockRow}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
                      <span style={{ color: '#71717A', fontWeight: '600', width: '28px' }}>{row.rank}</span>
                      <div>
                        <div style={{ fontWeight: '700', color: '#FFFFFF' }}>{row.symbol}</div>
                        <div style={{ fontSize: '0.75rem', color: '#71717A' }}>{row.name}</div>
                      </div>
                    </div>
                    <span
                      style={{
                        ...styles.mockBiasPill,
                        color: row.color,
                        borderColor: row.color
                      }}
                    >
                      {row.bias}
                    </span>
                    <span style={{ fontWeight: '900', fontSize: '1.15rem', color: row.color }}>
                      {row.score}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </section>

      {/* 3 PRODUCT SHOWCASE CARDS */}
      <section id="features" style={styles.section}>
        <div style={styles.sectionHeader}>
          <span style={styles.sectionKicker}>BUILT FOR FUNDAMENTAL CLARITY</span>
          <h2 style={styles.sectionTitle}>Everything You Need Before Entering a Setup</h2>
        </div>

        <div style={styles.featureGrid}>
          <div style={styles.featureCard}>
            <div style={styles.featureTag}>01 / ASSET RANKINGS</div>
            <h3 style={styles.featureTitle}>Spot Strong vs. Weak in 3 Seconds</h3>
            <p style={styles.featureDesc}>
              Compare DXY, Gold, Silver, NAS100, US30, SPX, and Russell 2000 side by side. Instantly see where institutional COT flows diverge from macro growth.
            </p>
            <div style={styles.miniStatBox}>
              <div style={styles.miniStatRow}>
                <span>DXY Composite</span>
                <span style={{ color: '#00ff88', fontWeight: '800' }}>+12 (STRONGLY BULLISH)</span>
              </div>
              <div style={styles.miniStatRow}>
                <span>XAUUSD Composite</span>
                <span style={{ color: '#ff3366', fontWeight: '800' }}>-9 (BEARISH)</span>
              </div>
            </div>
          </div>

          <div style={styles.featureCard}>
            <div style={styles.featureTag}>02 / 3-PILLAR SCORING</div>
            <h3 style={styles.featureTitle}>Weighted Composite Conviction</h3>
            <p style={styles.featureDesc}>
              Every asset is scored across three core institutional pillars—Economic Health, Positioning &amp; Flows, and Technical Momentum—so you never trade a single headline in isolation.
            </p>
            <div style={styles.miniStatBox}>
              <div style={styles.miniStatRow}>
                <span>Economic Health</span>
                <span style={{ color: '#00ff88', fontWeight: '700' }}>+7</span>
              </div>
              <div style={styles.miniStatRow}>
                <span>Positioning &amp; Flows</span>
                <span style={{ color: '#00ff88', fontWeight: '700' }}>+2</span>
              </div>
              <div style={styles.miniStatRow}>
                <span>Technical Momentum</span>
                <span style={{ color: '#00ff88', fontWeight: '700' }}>+1</span>
              </div>
            </div>
          </div>

          <div style={styles.featureCard}>
            <div style={styles.featureTag}>03 / AUTOMATED RELEASES</div>
            <h3 style={styles.featureTitle}>Actual vs. Estimate Tracking</h3>
            <p style={styles.featureDesc}>
              GDP, Core PCE, CPI, NFP, ISM PMIs, and Retail Sales are automatically scored against consensus forecasts and logged in your Recent Shifts feed.
            </p>
            <div style={styles.miniStatBox}>
              <div style={styles.miniStatRow}>
                <span>GDP (QoQ)</span>
                <span style={{ color: '#00ff88', fontWeight: '700' }}>Act: 3.40 / Est: 3.20 (+1)</span>
              </div>
              <div style={styles.miniStatRow}>
                <span>Unemployment Rate</span>
                <span style={{ color: '#00ff88', fontWeight: '700' }}>Act: 4.10 / Est: 4.20 (+1)</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 2-TIER ACCESS / PRICING */}
      <section id="pricing" style={styles.section}>
        <div style={styles.sectionHeader}>
          <span style={styles.sectionKicker}>CHOOSE YOUR ACCESS LEVEL</span>
          <h2 style={styles.sectionTitle}>Start Free or Unlock the Full Terminal</h2>
        </div>

        <div style={styles.pricingGrid}>
          {/* FREE TIER */}
          <div style={styles.pricingCard}>
            <div style={styles.tierLabel}>COMMUNITY TIER</div>
            <div style={styles.priceRow}>
              <span style={styles.priceAmount}>R0</span>
              <span style={styles.pricePeriod}>/ forever</span>
            </div>
            <p style={styles.tierDesc}>
              Follow along with weekly macro commentary and high-impact release breakdowns inside our free trader group.
            </p>
            <ul style={styles.checkList}>
              <li style={styles.checkItem}>✓ Free WhatsApp Community Access</li>
              <li style={styles.checkItem}>✓ Weekly DXY, Gold &amp; Indices Macro Notes</li>
              <li style={styles.checkItem}>✓ High-Impact Economic Calendar Alerts</li>
            </ul>
            <a
              href={CONFIG.freeWhatsappUrl}
              target="_blank"
              rel="noreferrer"
              style={styles.tierBtnSecondary}
            >
              Join Free WhatsApp Group
            </a>
          </div>

          {/* FOUNDING MEMBER PASS. */}
          <div style={{ ...styles.pricingCard, ...styles.pricingCardFeatured }}>
            <div style={styles.featuredBadge}>FOUNDING MEMBER PASS</div>
            <div style={styles.tierLabel}>FULL TERMINAL + VIP DESK</div>
            <div style={styles.priceRow}>
              <span style={styles.priceAmount}>R499</span>
              <span style={styles.pricePeriod}>/ month </span>
            </div>
            <p style={styles.tierDesc}>
              Full 24/7 access to the live ApexData terminal plus direct access to our private Premium WhatsApp desk.
            </p>
            <ul style={styles.checkList}>
              <li style={styles.checkItem}>✓ Full 24/7 Access to ApexData Web Terminal</li>
              <li style={styles.checkItem}>✓ Live Asset Rankings (FX, Metals &amp; 4 US Indices)</li>
              <li style={styles.checkItem}>✓ Automated Economic Data &amp; COT Shift Logs</li>
              <li style={styles.checkItem}>✓ 60-Day Historical Macro Trend Charts</li>
              <li style={styles.checkItem}>✓ Private Premium WhatsApp Group Access</li>
            </ul>
            <a
              href={CONFIG.checkoutUrl}
              target={CONFIG.checkoutUrl.startsWith('http') ? '_blank' : undefined}
              rel="noreferrer"
              style={styles.tierBtnPrimary}
            >
              Get Founding Member Access
            </a>
          </div>
        </div>
      </section>

      {/* FOOTER */}
      <footer style={styles.footer}>
        <div style={styles.footerInner}>
          <div style={{ marginBottom: '20px' }}>
            <LogoDark width={220} height={75} />
          </div>

          <div style={styles.socialRow}>
            <a href={CONFIG.socials.youtube} target="_blank" rel="noreferrer" style={styles.socialLink}>YouTube</a>
            <a href={CONFIG.socials.tiktok} target="_blank" rel="noreferrer" style={styles.socialLink}>TikTok</a>
            <a href={CONFIG.socials.instagram} target="_blank" rel="noreferrer" style={styles.socialLink}>Instagram</a>
            <a href={CONFIG.socials.x} target="_blank" rel="noreferrer" style={styles.socialLink}>X (Twitter)</a>
          </div>

          <p style={styles.disclaimer}>
            Risk Disclaimer: ApexData and The University of Forex provide macroeconomic data aggregation and educational market research only. Nothing on this platform constitutes financial advice or a solicitation to buy or sell any financial instrument. Trading leveraged CFDs, forex, and indices carries a high level of risk.
          </p>
          <p style={styles.copyright}>
            © {new Date().getFullYear()} The University of Forex · ApexData Terminal. All rights reserved.
          </p>
        </div>
      </footer>
    </div>
  );
}

const styles = {
  page: { backgroundColor: '#000000', color: '#FFFFFF', minHeight: '100vh', fontFamily: "'Inter', 'Segoe UI', sans-serif" },
  navbar: { position: 'sticky', top: 0, zIndex: 50, backgroundColor: 'rgba(11, 11, 13, 0.9)', backdropFilter: 'blur(10px)', borderBottom: '1px solid #1E1E24' },
  navInner: { maxWidth: '1200px', margin: '0 auto', padding: '16px 24px', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' },
  brandGroup: { display: 'flex', alignItems: 'center', gap: '12px' },
  brandText: { fontSize: '1.25rem', fontWeight: '900', letterSpacing: '2px', color: '#FFFFFF' },
  brandTag: { fontSize: '0.7rem', fontWeight: '700', letterSpacing: '1px', color: '#71717A', borderLeft: '1px solid #27272A', paddingLeft: '12px' },
  navActions: { display: 'flex', alignItems: 'center', gap: '20px' },
  navLink: { color: '#A1A1AA', textDecoration: 'none', fontSize: '0.9rem', fontWeight: '500' },
  loginBtn: { backgroundColor: '#18181B', color: '#FFFFFF', border: '1px solid #27272A', borderRadius: '6px', padding: '8px 16px', fontSize: '0.88rem', fontWeight: '600', cursor: 'pointer' },

  heroSection: { position: 'relative', padding: '72px 24px 60px', overflow: 'hidden', borderBottom: '1px solid #18181B' },
  heroGlow: { position: 'absolute', top: '-120px', left: '50%', transform: 'translateX(-50%)', width: '700px', height: '350px', background: 'radial-gradient(circle, rgba(37,99,235,0.22) 0%, rgba(0,0,0,0) 70%)', pointerEvents: 'none' },
  heroContainer: { maxWidth: '1000px', margin: '0 auto', textAlign: 'center', position: 'relative', zIndex: 1 },
  heroBadge: { display: 'inline-block', padding: '6px 14px', borderRadius: '999px', backgroundColor: 'rgba(37, 99, 235, 0.14)', border: '1px solid rgba(37, 99, 235, 0.4)', color: '#60A5FA', fontSize: '0.75rem', fontWeight: '700', letterSpacing: '1.2px', marginBottom: '20px' },
  heroTitle: { fontSize: 'clamp(2.2rem, 5vw, 3.6rem)', fontWeight: '900', letterSpacing: '-0.03em', lineHeight: 1.1, margin: '0 0 20px' },
  heroSubtitle: { maxWidth: '680px', margin: '0 auto 32px', color: '#A1A1AA', fontSize: '1.08rem', lineHeight: 1.6 },
  heroCtaRow: { display: 'flex', justifyContent: 'center', gap: '16px', flexWrap: 'wrap', marginBottom: '48px' },
  primaryCta: { backgroundColor: '#2563EB', color: '#FFFFFF', textDecoration: 'none', padding: '14px 28px', borderRadius: '8px', fontWeight: '700', fontSize: '0.98rem', boxShadow: '0 8px 24px rgba(37, 99, 235, 0.35)' },
  secondaryCta: { backgroundColor: '#141418', color: '#E4E4E7', textDecoration: 'none', padding: '14px 24px', borderRadius: '8px', fontWeight: '600', fontSize: '0.98rem', border: '1px solid #27272A' },

  previewFrame: { backgroundColor: '#0B0B0D', border: '1px solid #222228', borderRadius: '12px', overflow: 'hidden', textAlign: 'left', boxShadow: '0 24px 60px rgba(0,0,0,0.85)' },
  previewTopBar: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '12px 18px', backgroundColor: '#121216', borderBottom: '1px solid #1E1E24', gap: '12px' },
  windowDots: { display: 'flex', gap: '6px' },
  dot: { width: '10px', height: '10px', borderRadius: '50%' },
  previewUrl: { color: '#71717A', fontSize: '0.8rem', fontFamily: 'monospace' },
  liveBadge: { color: '#00ff88', fontSize: '0.72rem', fontWeight: '700', letterSpacing: '0.8px' },
  videoWrapper: { position: 'relative', paddingBottom: '56.25%', height: 0 },
  videoIframe: { position: 'absolute', top: 0, left: 0, width: '100%', height: '100%', border: 'none' },
  mockTerminalBody: { padding: '24px' },
  mockHeader: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderBottom: '2px solid #2563EB', paddingBottom: '12px', marginBottom: '12px' },
  mockRow: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '12px 14px', borderBottom: '1px solid #18181D' },
  mockBiasPill: { padding: '4px 10px', borderRadius: '4px', fontSize: '0.72rem', fontWeight: '700', border: '1px solid', letterSpacing: '0.5px' },

  section: { maxWidth: '1150px', margin: '0 auto', padding: '72px 24px' },
  sectionHeader: { textAlign: 'center', marginBottom: '48px' },
  sectionKicker: { color: '#2563EB', fontSize: '0.78rem', fontWeight: '800', letterSpacing: '1.5px', display: 'block', marginBottom: '10px' },
  sectionTitle: { fontSize: 'clamp(1.7rem, 3.5vw, 2.4rem)', fontWeight: '800', margin: 0 },

  featureGrid: { display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))', gap: '24px' },
  featureCard: { backgroundColor: '#111111', border: '1px solid #222222', borderRadius: '10px', padding: '28px', display: 'flex', flexDirection: 'column', justifyContent: 'space-between' },
  featureTag: { color: '#60A5FA', fontSize: '0.75rem', fontWeight: '700', letterSpacing: '1px', marginBottom: '12px' },
  featureTitle: { fontSize: '1.25rem', fontWeight: '700', margin: '0 0 12px' },
  featureDesc: { color: '#A1A1AA', fontSize: '0.94rem', lineHeight: 1.6, margin: '0 0 20px' },
  miniStatBox: { backgroundColor: '#08080A', border: '1px solid #1E1E24', borderRadius: '8px', padding: '14px', display: 'flex', flexDirection: 'column', gap: '8px', fontSize: '0.84rem', color: '#D4D4D8' },
  miniStatRow: { display: 'flex', justifyContent: 'space-between', alignItems: 'center' },

  pricingGrid: { display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '28px', maxWidth: '900px', margin: '0 auto' },
  pricingCard: { backgroundColor: '#111111', border: '1px solid #222222', borderRadius: '12px', padding: '32px', display: 'flex', flexDirection: 'column', position: 'relative' },
  pricingCardFeatured: { border: '2px solid #2563EB', backgroundColor: '#0E121B' },
  featuredBadge: { position: 'absolute', top: '-13px', left: '24px', backgroundColor: '#2563EB', color: '#FFFFFF', fontSize: '0.72rem', fontWeight: '800', letterSpacing: '1px', padding: '4px 12px', borderRadius: '4px' },
  tierLabel: { color: '#888888', fontSize: '0.8rem', fontWeight: '700', letterSpacing: '1px', marginBottom: '10px' },
  priceRow: { display: 'flex', alignItems: 'baseline', gap: '8px', marginBottom: '14px' },
  priceAmount: { fontSize: '2.6rem', fontWeight: '900', color: '#FFFFFF' },
  pricePeriod: { color: '#888888', fontSize: '0.92rem' },
  tierDesc: { color: '#A1A1AA', fontSize: '0.92rem', lineHeight: 1.5, marginBottom: '24px' },
  checkList: { listStyle: 'none', padding: 0, margin: '0 0 28px', display: 'flex', flexDirection: 'column', gap: '12px', flex: 1 },
  checkItem: { color: '#E4E4E7', fontSize: '0.92rem' },
  tierBtnPrimary: { display: 'block', textAlign: 'center', backgroundColor: '#2563EB', color: '#FFFFFF', textDecoration: 'none', padding: '14px', borderRadius: '8px', fontWeight: '700', fontSize: '0.96rem' },
  tierBtnSecondary: { display: 'block', textAlign: 'center', backgroundColor: '#18181B', color: '#FFFFFF', textDecoration: 'none', padding: '14px', borderRadius: '8px', fontWeight: '600', fontSize: '0.96rem', border: '1px solid #27272A' },

  footer: { borderTop: '1px solid #18181B', padding: '48px 24px', textAlign: 'center', backgroundColor: '#08080A' },
  footerInner: { maxWidth: '800px', margin: '0 auto', display: 'flex', flexDirection: 'column', alignItems: 'center' },
  socialRow: { display: 'flex', gap: '24px', flexWrap: 'wrap', justifyContent: 'center', marginBottom: '24px' },
  socialLink: { color: '#A1A1AA', textDecoration: 'none', fontSize: '0.9rem', fontWeight: '600' },
  disclaimer: { color: '#52525B', fontSize: '0.78rem', lineHeight: 1.6, marginBottom: '12px' },
  copyright: { color: '#71717A', fontSize: '0.8rem', margin: 0 }
};

export default LandingPage;