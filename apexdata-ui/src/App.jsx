import { useState, useEffect } from 'react'
import { BarChart, Bar, ReferenceLine, ReferenceArea, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from 'recharts'
import LogoDark from './LogoDark'
import { CotSummaryView, CotHistoryView } from './CotReportViews'

function App() {
  const [summary, setSummary] = useState(null)
  const [history, setHistory] = useState([])
  const [shifts, setShifts] = useState([])
  const [goldSummary, setGoldSummary] = useState(null)
  const [silverSummary, setSilverSummary] = useState(null)
  const [nasdaqSummary, setNasdaqSummary] = useState(null)
  const [dowSummary, setDowSummary] = useState(null)
  const [sp500Summary, setSp500Summary] = useState(null)
  const [russell2000Summary, setRussell2000Summary] = useState(null)
  const [loading, setLoading] = useState(true)

  // Navigation & layout state
  const [activePage, setActivePage] = useState('dashboard')
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false)
  const [activeAsset, setActiveAsset] = useState('DXY')
  const [hoveredRow, setHoveredRow] = useState(null)
  const [cotMenuOpen, setCotMenuOpen] = useState(true)
  const [cotSymbol, setCotSymbol] = useState('XAUUSD')

  useEffect(() => {
    const baseUrl = 'https://apexdata-production-dc24.up.railway.app';

    Promise.all([
      fetch(`${baseUrl}/api/dashboard/summary`).then(res => {
        if (!res.ok) throw new Error(`Summary API failed with status ${res.status}`);
        return res.json();
      }),
      fetch(`${baseUrl}/api/dashboard/history`).then(res => {
        if (!res.ok) throw new Error(`History API failed with status ${res.status}`);
        return res.json();
      }),
      fetch(`${baseUrl}/api/dashboard/shifts`).then(res => {
        if (!res.ok) return [];
        return res.json();
      }).catch(() => []),
      fetch(`${baseUrl}/api/dashboard/gold`).then(res => res.ok ? res.json() : null).catch(() => null),
      fetch(`${baseUrl}/api/dashboard/silver`).then(res => res.ok ? res.json() : null).catch(() => null),
      fetch(`${baseUrl}/api/dashboard/nasdaq`).then(res => res.ok ? res.json() : null).catch(() => null),
      fetch(`${baseUrl}/api/dashboard/dow`).then(res => res.ok ? res.json() : null).catch(() => null),
      fetch(`${baseUrl}/api/dashboard/sp500`).then(res => res.ok ? res.json() : null).catch(() => null),
      fetch(`${baseUrl}/api/dashboard/russell2000`).then(res => res.ok ? res.json() : null).catch(() => null)
    ])
      .then(([summaryData, historyData, shiftsData, goldData, silverData, nasdaqData, dowData, sp500Data, russellData]) => {
        setSummary(summaryData);
        setShifts(Array.isArray(shiftsData) ? shiftsData : []);
        setGoldSummary(goldData);
        setSilverSummary(silverData);
        setNasdaqSummary(nasdaqData);
        setDowSummary(dowData);
        setSp500Summary(sp500Data);
        setRussell2000Summary(russellData);

        if (Array.isArray(historyData)) {
          const formattedHistory = historyData.map(item => ({
            ...item,
            displayDate: new Date(item.timestamp).toLocaleDateString('en-US', { month: 'short', day: 'numeric' })
          }));
          setHistory(formattedHistory);
        }
        setLoading(false);
      })
      .catch(error => {
        console.error("Error fetching data:", error);
        setSummary(null);
        setLoading(false);
      });
  }, []);

  if (loading) return <div style={styles.loading}>Initializing ApexData Engine...</div>
  if (!summary) return <div style={styles.loading}>Failed to load market data.</div>

  const getCompositeScoreColor = (score) => {
    if (score >= 4) return '#00ff88';
    if (score <= -4) return '#ff3366';
    return '#888888';
  };

  const getMetricScoreColor = (score) => {
    if (score > 0) return '#00ff88';
    if (score < 0) return '#ff3366';
    return '#888888';
  };

  const getScoreBg = (score) => {
    if (score > 0) return 'rgba(0, 255, 136, 0.08)';
    if (score < 0) return 'rgba(255, 51, 102, 0.08)';
    return 'rgba(255, 255, 255, 0.03)';
  };

  const getActualValueColor = (scoreDelta) => {
    if (scoreDelta > 0) return '#00ff88';
    if (scoreDelta < 0) return '#ff3366';
    return '#FFFFFF';
  };

  const INVERTED_SHIFT_METRICS = [
    'unemployment rate',
    'initial jobless claims'
  ];

  const getShiftActualColor = (shift) => {
    const actual = Number(shift.newActual ?? shift.new_actual);
    const estimate = Number(shift.estimateValue ?? shift.estimate_value);
    const name = (shift.metricName || shift.metric_name || '').toLowerCase();

    if (Number.isNaN(actual) || Number.isNaN(estimate) || actual === estimate) {
      return '#FFFFFF';
    }

    const isInverted = INVERTED_SHIFT_METRICS.some(m => name.includes(m));
    const isUsdBullish = isInverted ? actual < estimate : actual > estimate;

    return isUsdBullish ? '#00ff88' : '#ff3366';
  };

  const formatCategory = (cat) => {
    return cat ? cat.replace(/_/g, ' ').replace(/\b\w/g, l => l.toUpperCase()) : '';
  };

  const formatSigned = (val) => {
    const num = val ?? 0;
    return num > 0 ? `+${num}` : `${num}`;
  };

  // Formats "2026-11-18T19:30:06" -> "18 Nov"
  const formatShortDate = (dateString) => {
    if (!dateString) return null;
    const date = new Date(dateString);
    if (isNaN(date.getTime())) return null;
    return date.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
  };

  const CustomTooltip = ({ active, payload, label }) => {
    if (active && payload && payload.length) {
      return (
        <div style={styles.tooltip}>
          <p style={styles.tooltipLabel}>{label}</p>
          <p style={{ color: '#FFFFFF', fontWeight: 'bold' }}>
            Score: <span style={{ color: getCompositeScoreColor(payload[0].value) }}>{payload[0].value}</span>
          </p>
          <p style={{ color: '#888888', fontSize: '0.8rem', marginTop: '4px' }}>
            Bias: {payload[0].payload.biasLabel || payload[0].payload.bias_label || 'Neutral'}
          </p>
        </div>
      );
    }
    return null;
  };

  const CATEGORY_ORDER = [
    'ECONOMIC_GROWTH',
    'JOB_MARKET',
    'INFLATION',
    'INSTITUTIONAL_ACTIVITY',
    'CAPITAL_FLOWS',
    'TECHNICALS'
  ];

  // Build & sort Asset Rankings (Most Bullish -> Most Bearish)
  const rankedAssets = [
    { id: 'DXY', symbol: 'DXY', name: 'US Dollar', data: summary },
    { id: 'XAUUSD', symbol: 'XAUUSD', name: 'Gold', data: goldSummary },
    { id: 'XAGUSD', symbol: 'XAGUSD', name: 'Silver', data: silverSummary },
    { id: 'NAS100', symbol: 'NAS100', name: 'Nasdaq 100', data: nasdaqSummary },
    { id: 'US30', symbol: 'US30', name: 'Dow Jones', data: dowSummary },
    { id: 'SPX', symbol: 'SPX', name: 'S&P 500', data: sp500Summary },
    { id: 'RUT', symbol: 'RUT', name: 'Russell 2000', data: russell2000Summary }
  ]
    .filter(asset => asset.data !== null)
    .map(asset => ({
      ...asset,
      score: asset.data.totalScore ?? 0,
      bias: asset.data.biasLabel || asset.data.overallBias || 'NEUTRAL',
      cats: asset.data.categoryScores || {}
    }))
    .sort((a, b) => b.score - a.score);

  let activeSummaryData = summary;
  if (activeAsset === 'XAUUSD') activeSummaryData = goldSummary;
  if (activeAsset === 'XAGUSD') activeSummaryData = silverSummary;
  if (activeAsset === 'NAS100') activeSummaryData = nasdaqSummary;
  if (activeAsset === 'US30') activeSummaryData = dowSummary;
  if (activeAsset === 'SPX') activeSummaryData = sp500Summary;
  if (activeAsset === 'RUT') activeSummaryData = russell2000Summary;

  const activeScore = activeSummaryData?.totalScore ?? 0;
  const activeBias = activeSummaryData?.biasLabel || activeSummaryData?.overallBias || 'NEUTRAL';

  let activePillars = [];
  if (activeAsset === 'XAUUSD' && goldSummary) {
    activePillars = [
      { name: 'USD Macro Inversion', score: goldSummary.invertedMacroBaseline ?? goldSummary.macroHealth ?? 0 },
      { name: 'Positioning & Flows', score: goldSummary.cotScore ?? goldSummary.positioningAndFlows ?? 0 },
      { name: 'Technical Momentum', score: goldSummary.technicalScore ?? goldSummary.technicalMomentum ?? 0 }
    ];
  } else if (activeAsset === 'XAGUSD' && silverSummary) {
    activePillars = [
      { name: 'USD Macro Inversion', score: silverSummary.invertedMacroBaseline ?? silverSummary.macroHealth ?? 0 },
      { name: 'Positioning & Flows', score: silverSummary.cotScore ?? silverSummary.positioningAndFlows ?? 0 },
      { name: 'Technical Momentum', score: silverSummary.technicalScore ?? silverSummary.technicalMomentum ?? 0 }
    ];
  } else if (activeAsset === 'NAS100' && nasdaqSummary) {
    activePillars = [
      { name: 'Economic Health', score: nasdaqSummary.invertedMacroBaseline ?? nasdaqSummary.macroHealth ?? 0 },
      { name: 'Positioning & Flows', score: nasdaqSummary.cotScore ?? nasdaqSummary.positioningAndFlows ?? 0 },
      { name: 'Technical Momentum', score: nasdaqSummary.technicalScore ?? nasdaqSummary.technicalMomentum ?? 0 }
    ];
  } else if (activeAsset === 'US30' && dowSummary) {
    activePillars = [
      { name: 'Economic Health', score: dowSummary.invertedMacroBaseline ?? dowSummary.macroHealth ?? 0 },
      { name: 'Positioning & Flows', score: dowSummary.cotScore ?? dowSummary.positioningAndFlows ?? 0 },
      { name: 'Technical Momentum', score: dowSummary.technicalScore ?? dowSummary.technicalMomentum ?? 0 }
    ];
  } else if (activeAsset === 'SPX' && sp500Summary) {
    activePillars = [
      { name: 'Economic Health', score: sp500Summary.invertedMacroBaseline ?? sp500Summary.macroHealth ?? 0 },
      { name: 'Positioning & Flows', score: sp500Summary.cotScore ?? sp500Summary.positioningAndFlows ?? 0 },
      { name: 'Technical Momentum', score: sp500Summary.technicalScore ?? sp500Summary.technicalMomentum ?? 0 }
    ];
  } else if (activeAsset === 'RUT' && russell2000Summary) {
    activePillars = [
      { name: 'Economic Health', score: russell2000Summary.invertedMacroBaseline ?? russell2000Summary.macroHealth ?? 0 },
      { name: 'Positioning & Flows', score: russell2000Summary.cotScore ?? russell2000Summary.positioningAndFlows ?? 0 },
      { name: 'Technical Momentum', score: russell2000Summary.technicalScore ?? russell2000Summary.technicalMomentum ?? 0 }
    ];
  } else if (summary) {
    activePillars = [
      { name: 'Economic Health', score: (summary.categoryScores?.ECONOMIC_GROWTH || 0) + (summary.categoryScores?.JOB_MARKET || 0) + (summary.categoryScores?.INFLATION || 0) },
      { name: 'Positioning & Flows', score: (summary.categoryScores?.CAPITAL_FLOWS || 0) + (summary.categoryScores?.INSTITUTIONAL_ACTIVITY || 0) },
      { name: 'Technical Momentum', score: (summary.categoryScores?.TECHNICALS || 0) }
    ];
  }

  const sixtyDaysAgo = new Date();
  sixtyDaysAgo.setDate(sixtyDaysAgo.getDate() - 60);

  const rawFilteredHistory = history.filter(item => {
    const itemDate = new Date(item.timestamp);
    if (itemDate < sixtyDaysAgo) return false;
    if (activeAsset === 'DXY') return item.currency === 'USD' || !item.currency;
    return item.currency === activeAsset;
  });

  const dailyMap = new Map();
  rawFilteredHistory.forEach(item => {
    dailyMap.set(item.displayDate, item);
  });
  const activeHistory = Array.from(dailyMap.values());

  const chartTitle = activeAsset === 'XAUUSD' ? 'GOLD MACRO TREND' :
                     activeAsset === 'XAGUSD' ? 'SILVER MACRO TREND' :
                     activeAsset === 'NAS100' ? 'NASDAQ 100 MACRO TREND' :
                     activeAsset === 'US30' ? 'US30 MACRO TREND' :
                     activeAsset === 'SPX' ? 'S&P 500 MACRO TREND' :
                     activeAsset === 'RUT' ? 'RUSSELL 2000 MACRO TREND' :
                     'USD MACRO TREND';

  return (
    <div style={styles.appShell}>
      {/* COLLAPSIBLE LEFT SIDEBAR */}
      <aside style={{ ...styles.sidebar, width: sidebarCollapsed ? '72px' : '240px' }}>
        <div style={styles.sidebarBrand}>
          {!sidebarCollapsed ? (
            <span style={styles.brandText}>APEX<span style={{ color: '#2563EB' }}>DATA</span></span>
          ) : (
            <span style={{ ...styles.brandText, color: '#2563EB' }}>AD</span>
          )}
        </div>

        <nav style={styles.navList}>
          <button
            onClick={() => setActivePage('dashboard')}
            style={{
              ...styles.navItem,
              ...(activePage === 'dashboard' ? styles.navItemActive : {}),
              justifyContent: sidebarCollapsed ? 'center' : 'flex-start'
            }}
            title="Macro Dashboard"
          >
            <span style={styles.navIcon}>📊</span>
            {!sidebarCollapsed && <span>Macro Dashboard</span>}
          </button>

          <button
            onClick={() => setActivePage('rankings')}
            style={{
              ...styles.navItem,
              ...(activePage === 'rankings' ? styles.navItemActive : {}),
              justifyContent: sidebarCollapsed ? 'center' : 'flex-start'
            }}
            title="Asset Rankings"
          >
            <span style={styles.navIcon}>🏆</span>
            {!sidebarCollapsed && <span>Asset Rankings</span>}
          </button>

          <button
            onClick={() => setActivePage('shifts')}
            style={{
              ...styles.navItem,
              ...(activePage === 'shifts' ? styles.navItemActive : {}),
              justifyContent: sidebarCollapsed ? 'center' : 'flex-start'
            }}
            title="Recent Shifts"
          >
            <span style={styles.navIcon}>⚡</span>
            {!sidebarCollapsed && <span>Recent Shifts</span>}
          </button>

          {/* COLLAPSIBLE COT REPORT TAB */}
          <button
            onClick={() => {
              if (sidebarCollapsed) {
                setActivePage('cot-summary')
              } else {
                setCotMenuOpen(!cotMenuOpen)
              }
            }}
            style={{
              ...styles.navItem,
              ...(activePage.startsWith('cot-') ? styles.navItemActive : {}),
              justifyContent: sidebarCollapsed ? 'center' : 'space-between'
            }}
            title="COT Report"
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <span style={styles.navIcon}>🏛️</span>
              {!sidebarCollapsed && <span>COT Report</span>}
            </div>
            {!sidebarCollapsed && (
              <span style={{ fontSize: '0.75rem', color: '#888888' }}>
                {cotMenuOpen ? '▾' : '▸'}
              </span>
            )}
          </button>

          {!sidebarCollapsed && cotMenuOpen && (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '4px', paddingLeft: '28px' }}>
              <button
                onClick={() => setActivePage('cot-summary')}
                style={{
                  ...styles.navItem,
                  padding: '8px 12px',
                  fontSize: '0.88rem',
                  ...(activePage === 'cot-summary' ? styles.navItemActive : {})
                }}
              >
                COT Summary
              </button>
              <button
                onClick={() => setActivePage('cot-history')}
                style={{
                  ...styles.navItem,
                  padding: '8px 12px',
                  fontSize: '0.88rem',
                  ...(activePage === 'cot-history' ? styles.navItemActive : {})
                }}
              >
                COT History
              </button>
            </div>
          )}
        </nav>

        <button
          onClick={() => setSidebarCollapsed(!sidebarCollapsed)}
          style={styles.collapseBtn}
          title={sidebarCollapsed ? 'Expand Sidebar' : 'Collapse Sidebar'}
        >
          {sidebarCollapsed ? '›' : '‹ Collapse'}
        </button>
      </aside>

      {/* MAIN CONTENT AREA */}
      <main style={styles.mainContent}>
        {activePage === 'dashboard' ? (
          <>
            <header style={styles.header}>
              <div style={{ display: 'flex', justifyContent: 'center', marginBottom: '30px' }}>
                <LogoDark width={350} height={120} />
              </div>

              <div style={styles.summaryCard}>
                <div style={styles.summaryHeader}>
                  <select
                    value={activeAsset}
                    onChange={(e) => setActiveAsset(e.target.value)}
                    style={styles.dropdown}
                  >
                    <option value="DXY" style={{ backgroundColor: '#111111' }}>US DOLLAR (DXY)</option>
                    {goldSummary && <option value="XAUUSD" style={{ backgroundColor: '#111111' }}>GOLD (XAUUSD)</option>}
                    {silverSummary && <option value="XAGUSD" style={{ backgroundColor: '#111111' }}>SILVER (XAGUSD)</option>}
                    {nasdaqSummary && <option value="NAS100" style={{ backgroundColor: '#111111' }}>NASDAQ 100</option>}
                    {dowSummary && <option value="US30" style={{ backgroundColor: '#111111' }}>US30 (DOW)</option>}
                    {sp500Summary && <option value="SPX" style={{ backgroundColor: '#111111' }}>S&P 500 (SPX)</option>}
                    {russell2000Summary && <option value="RUT" style={{ backgroundColor: '#111111' }}>RUSSELL 2000 (RUT)</option>}
                  </select>

                  <span style={{ fontSize: '2.5rem', fontWeight: '900', color: getCompositeScoreColor(activeScore) }}>
                    {activeScore > 0 ? `+${activeScore}` : activeScore}
                  </span>
                </div>

                <div style={styles.summaryBiasContainer}>
                  <span style={styles.summaryBiasLabel}>COMPOSITE BIAS</span>
                  <div style={{ ...styles.summaryBiasValue, color: getCompositeScoreColor(activeScore) }}>
                    {activeBias}
                  </div>
                </div>

                <div style={styles.pillarBox}>
                  {activePillars.map((pillar) => (
                    <div key={pillar.name} style={styles.pillarRow}>
                      <span style={styles.pillarName}>{pillar.name}</span>
                      <span style={{ ...styles.pillarScore, color: getMetricScoreColor(pillar.score) }}>
                        {pillar.score > 0 ? `+${pillar.score}` : pillar.score}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            </header>

            {activeHistory.length > 0 && (
              <div style={styles.chartSection}>
                <div style={styles.cardHeader}>
                  <h2 style={styles.cardTitle}>{chartTitle}</h2>
                </div>
                <div style={styles.chartWrapper}>
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={activeHistory} margin={{ top: 10, right: 10, left: -20, bottom: 0 }} barCategoryGap="10%">
                      <CartesianGrid strokeDasharray="3 3" stroke="#222222" vertical={false} />
                      <XAxis dataKey="displayDate" stroke="#888888" tick={{ fill: '#888888', fontSize: 12 }} tickMargin={10} minTickGap={40} />
                      <YAxis stroke="#888888" tick={{ fill: '#888888', fontSize: 12 }} domain={[-22, 22]} />
                      <Tooltip content={<CustomTooltip />} cursor={{ fill: '#1a1a1a' }} />
                      <ReferenceArea y1={10} y2={22} fill="#00ff88" fillOpacity={0.15} />
                      <ReferenceArea y1={4} y2={9.99} fill="#00ff88" fillOpacity={0.05} />
                      <ReferenceArea y1={-4} y2={-9.99} fill="#ff3366" fillOpacity={0.05} />
                      <ReferenceArea y1={-10} y2={-22} fill="#ff3366" fillOpacity={0.15} />
                      <ReferenceLine y={0} stroke="#444444" strokeWidth={2} />
                      <Bar dataKey="totalScore" fill="#E2E8F0" radius={[2, 2, 2, 2]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            )}

            <div style={styles.grid}>
              {CATEGORY_ORDER.map((category) => {
                const catScore = activeSummaryData?.categoryScores?.[category];
                if (catScore === undefined) return null;

                return (
                  <div key={category} style={styles.card}>
                    <div style={styles.cardHeader}>
                      <h2 style={styles.cardTitle}>{formatCategory(category)}</h2>
                      <span style={{ ...styles.catScoreBadge, color: getMetricScoreColor(catScore) }}>
                        {catScore > 0 ? '+' : ''}{catScore}
                      </span>
                    </div>
                    <div style={styles.metricList}>
                      {activeSummaryData?.metrics
                        ?.filter(m => m.category === category)
                        .map(metric => {
                          const updatedDate = formatShortDate(metric.lastUpdated || metric.last_updated);
                          return (
                            <div key={metric.name} style={styles.metricRow}>
                              <div style={styles.metricNameBlock}>
                                <div style={styles.metricName}>{metric.name}</div>
                                {updatedDate && (
                                  <div style={styles.metricUpdated}>Updated {updatedDate}</div>
                                )}
                              </div>
                              <div style={styles.metricValues}>
                                <span style={{ ...styles.actual, color: getActualValueColor(metric.scoreDelta) }}>
                                  Act: {Number(metric.actualValue).toFixed(2)}
                                </span>
                                {(metric.forecastValue !== 0 || ['ECONOMIC_GROWTH', 'JOB_MARKET', 'INFLATION'].includes(metric.category)) && (
                                  <span style={styles.estimate}>
                                    Est: {Number(metric.forecastValue).toFixed(2)}
                                  </span>
                                )}
                              </div>
                              <div style={{ ...styles.metricScore, color: getMetricScoreColor(metric.scoreDelta) }}>
                                {metric.scoreDelta > 0 ? '+' : ''}{metric.scoreDelta}
                              </div>
                            </div>
                          );
                        })}
                    </div>
                  </div>
                );
              })}
            </div>
          </>
        ) : activePage === 'rankings' ? (
          /* ASSET RANKINGS PAGE */
          <div style={styles.