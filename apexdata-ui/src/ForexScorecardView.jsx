import { useState, useEffect } from 'react'
import {
  BarChart,
  Bar,
  ReferenceLine,
  ReferenceArea,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer
} from 'recharts'
import LogoDark from './LogoDark'

const BASE_URL = 'https://apexdata-production-dc24.up.railway.app'

const PAIRS = [
  { code: 'EURUSD', label: 'EUR / USD' },
  { code: 'GBPUSD', label: 'GBP / USD' },
  { code: 'EURGBP', label: 'EUR / GBP' }
]

const CATEGORY_ORDER = [
  'ECONOMIC_GROWTH',
  'JOB_MARKET',
  'INFLATION',
  'INSTITUTIONAL_ACTIVITY',
  'CAPITAL_FLOWS',
  'TECHNICALS'
]

const formatCategory = (cat) =>
  cat ? cat.replace(/_/g, ' ').replace(/\b\w/g, (l) => l.toUpperCase()) : ''

const formatSigned = (val) => {
  const num = val ?? 0
  return num > 0 ? `+${num}` : `${num}`
}

const getCompositeColor = (score) => {
  if (score >= 4) return '#00ff88'
  if (score <= -4) return '#ff3366'
  return '#888888'
}

const getMetricColor = (score) => {
  if (score > 0) return '#00ff88'
  if (score < 0) return '#ff3366'
  return '#888888'
}

const formatRawValue = (category, m) => {
  const val = Number(m.actualValue)
  if (category === 'CAPITAL_FLOWS') {
    const rounded = Math.round(val)
    return `${rounded > 0 ? '+' : ''}${rounded} bps`
  }
  return `Act: ${val.toFixed(2)}`
}

const CustomTooltip = ({ active, payload, label }) => {
  if (active && payload && payload.length) {
    return (
      <div style={styles.tooltip}>
        <p style={styles.tooltipLabel}>{label}</p>
        <p style={{ color: '#FFFFFF', fontWeight: 'bold', margin: 0 }}>
          Score: <span style={{ color: getCompositeColor(payload[0].value) }}>{formatSigned(payload[0].value)}</span>
        </p>
        <p style={{ color: '#888888', fontSize: '0.8rem', margin: '4px 0 0 0' }}>
          Bias: {payload[0].payload.biasLabel || payload[0].payload.bias_label || 'Neutral'}
        </p>
      </div>
    )
  }
  return null
}

export default function ForexScorecardView({ history = [], selectedPair: controlledPair, onPairChange }) {
  const [internalPair, setInternalPair] = useState('EURUSD')
  const selectedPair = controlledPair ?? internalPair
  const handlePairChange = (pair) => {
    if (onPairChange) onPairChange(pair)
    else setInternalPair(pair)
  }

  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    setLoading(true)
    fetch(`${BASE_URL}/api/dashboard/pair/${selectedPair}`)
      .then((res) => (res.ok ? res.json() : null))
      .then((json) => {
        setData(json)
        setLoading(false)
      })
      .catch((err) => {
        console.error('Error fetching pair scorecard:', err)
        setData(null)
        setLoading(false)
      })
  }, [selectedPair])

  if (loading) {
    return <div style={styles.loading}>Loading {selectedPair} Scorecard...</div>
  }

  if (!data) {
    return <div style={styles.loading}>Failed to load {selectedPair} data.</div>
  }

  const sortedCategories = [...data.categories].sort(
    (a, b) => CATEGORY_ORDER.indexOf(a.category) - CATEGORY_ORDER.indexOf(b.category)
  )

  // Filter last 60 days of pair snapshots (deduped by day, matching Asset Scorecard)
  const sixtyDaysAgo = new Date()
  sixtyDaysAgo.setDate(sixtyDaysAgo.getDate() - 60)

  const dailyMap = new Map()
  history
    .filter((item) => item.currency === selectedPair && new Date(item.timestamp) >= sixtyDaysAgo)
    .forEach((item) => {
      dailyMap.set(item.displayDate, item)
    })
  const pairHistory = Array.from(dailyMap.values())

  const maxAbsScore = pairHistory.reduce((max, d) => Math.max(max, Math.abs(d.totalScore ?? 0)), 0)
  const yBound = Math.max(22, Math.ceil((maxAbsScore + 2) / 5) * 5)
  const pairLabel = PAIRS.find((p) => p.code === selectedPair)?.label || selectedPair

  return (
    <>
      <header style={styles.header}>
        <div style={{ display: 'flex', justifyContent: 'center', marginBottom: '30px' }}>
          <LogoDark width={350} height={120} />
        </div>

        <div style={styles.summaryCard}>
          <div style={styles.summaryHeader}>
            <select
              value={selectedPair}
              onChange={(e) => handlePairChange(e.target.value)}
              style={styles.dropdown}
            >
              {PAIRS.map((p) => (
                <option key={p.code} value={p.code} style={{ backgroundColor: '#111111' }}>
                  {p.label}
                </option>
              ))}
            </select>

            <div style={{ display: 'flex', alignItems: 'baseline', gap: '4px' }}>
              <span style={{ fontSize: '2.5rem', fontWeight: '900', color: getCompositeColor(data.totalScore) }}>
                {formatSigned(data.totalScore)}
              </span>
            </div>
          </div>

          <div style={styles.summaryBiasContainer}>
            <span style={styles.summaryBiasLabel}>PAIR COMPOSITE BIAS</span>
            <div style={{ ...styles.summaryBiasValue, color: getCompositeColor(data.totalScore) }}>
              {data.overallBias}
            </div>
          </div>

          <div style={styles.pillarBox}>
            {data.pillars.map((pillar) => (
              <div key={pillar.name} style={styles.pillarRow}>
                <span style={styles.pillarName}>{pillar.name}</span>
                <span style={{ ...styles.pillarScore, color: getMetricColor(pillar.score) }}>
                  {formatSigned(pillar.score)}
                </span>
              </div>
            ))}
          </div>
        </div>
      </header>

      {/* FOREX PAIR MACRO TREND CHART */}
      <div style={styles.chartSection}>
        <div style={styles.chartHeader}>
          <h2 style={styles.cardTitle}>{pairLabel} MACRO TREND</h2>
          {pairHistory.length > 0 && pairHistory.length < 3 && (
            <span style={styles.trackingNote}>Tracking started Jan 2027 · Updates daily at EOD</span>
          )}
        </div>
        {pairHistory.length > 0 ? (
          <div style={styles.chartWrapper}>
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={pairHistory} margin={{ top: 10, right: 10, left: -20, bottom: 0 }} barCategoryGap="10%">
                <CartesianGrid strokeDasharray="3 3" stroke="#222222" vertical={false} />
                <XAxis dataKey="displayDate" stroke="#888888" tick={{ fill: '#888888', fontSize: 12 }} tickMargin={10} minTickGap={40} />
                <YAxis stroke="#888888" tick={{ fill: '#888888', fontSize: 12 }} domain={[-yBound, yBound]} />
                <Tooltip content={<CustomTooltip />} cursor={{ fill: '#1a1a1a' }} />
                <ReferenceArea y1={10} y2={yBound} fill="#00ff88" fillOpacity={0.15} />
                <ReferenceArea y1={4} y2={9.99} fill="#00ff88" fillOpacity={0.05} />
                <ReferenceArea y1={-4} y2={-9.99} fill="#ff3366" fillOpacity={0.05} />
                <ReferenceArea y1={-10} y2={-yBound} fill="#ff3366" fillOpacity={0.15} />
                <ReferenceLine y={0} stroke="#444444" strokeWidth={2} />
                <Bar dataKey="totalScore" fill="#E2E8F0" radius={[2, 2, 2, 2]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <div style={styles.emptyChart}>
            Daily trend history for {pairLabel} begins logging at the next EOD snapshot (10:01 PM SAST).
          </div>
        )}
      </div>

      <div style={styles.grid}>
        {sortedCategories.map((cat) => (
          <div key={cat.category} style={styles.card}>
            <div style={styles.cardHeader}>
              <div>
                <h2 style={styles.cardTitle}>{formatCategory(cat.category)}</h2>
                {cat.mode === 'COMPARISON' && (
                  <div style={styles.spreadSub}>
                    {data.baseCurrency}: <strong style={{ color: getMetricColor(cat.baseScore) }}>{formatSigned(cat.baseScore)}</strong>
                    {' vs '}
                    {data.quoteCurrency}: <strong style={{ color: getMetricColor(cat.quoteScore) }}>{formatSigned(cat.quoteScore)}</strong>
                  </div>
                )}
              </div>
              <span style={{ ...styles.catScoreBadge, color: getMetricColor(cat.normalizedScore) }}>
                {formatSigned(cat.normalizedScore)}
              </span>
            </div>

            {cat.mode === 'COMPARISON' ? (
              <div style={styles.compareColumns}>
                {/* BASE CURRENCY COLUMN */}
                <div style={styles.col}>
                  <div style={styles.colHeader}>{data.baseCurrency}</div>
                  {cat.baseMetrics.map((m) => (
                    <div key={m.name} style={styles.miniRow}>
                      <span style={styles.miniName}>{m.name}</span>
                      <span style={{ ...styles.miniScore, color: getMetricColor(m.scoreDelta) }}>
                        {formatSigned(m.scoreDelta)}
                      </span>
                    </div>
                  ))}
                </div>

                {/* QUOTE CURRENCY COLUMN */}
                <div style={styles.col}>
                  <div style={styles.colHeader}>{data.quoteCurrency}</div>
                  {cat.quoteMetrics.map((m) => (
                    <div key={m.name} style={styles.miniRow}>
                      <span style={styles.miniName}>{m.name}</span>
                      <span style={{ ...styles.miniScore, color: getMetricColor(m.scoreDelta) }}>
                        {formatSigned(m.scoreDelta)}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : (
              /* RAW PAIR METRICS (CAPITAL FLOWS, COT & TECHNICALS) */
              <div style={styles.metricList}>
                {cat.baseMetrics.map((m) => (
                  <div key={m.name} style={styles.metricRow}>
                    <span style={styles.metricName}>{m.name}</span>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
                      <span style={{ color: '#CCCCCC', fontWeight: '600' }}>
                        {formatRawValue(cat.category, m)}
                      </span>
                      <span style={{ ...styles.metricScore, color: getMetricColor(m.scoreDelta) }}>
                        {formatSigned(m.scoreDelta)}
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        ))}
      </div>
    </>
  )
}

const styles = {
  loading: { color: '#2563EB', textAlign: 'center', padding: '80px 20px', fontSize: '1.1rem', fontFamily: 'monospace' },
  header: { maxWidth: '1400px', margin: '0 auto 40px' },
  summaryCard: { backgroundColor: '#232323', borderRadius: '8px', padding: '25px', boxShadow: '0 10px 15px -3px rgba(0, 0, 0, 0.5)', color: '#FFFFFF', maxWidth: '450px', width: '100%', margin: '0 auto' },
  summaryHeader: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderBottom: '1px solid #3a3a3a', paddingBottom: '15px' },
  dropdown: { backgroundColor: 'transparent', color: '#FFFFFF', fontWeight: '900', fontSize: '1.4rem', border: 'none', outline: 'none', cursor: 'pointer', appearance: 'none', paddingRight: '30px', backgroundImage: 'url("data:image/svg+xml;charset=US-ASCII,%3Csvg%20xmlns%3D%22http%3A%2F%2Fwww.w3.org%2F2000%2Fsvg%22%20width%3D%22292.4%22%20height%3D%22292.4%22%3E%3Cpath%20fill%3D%22%23FFFFFF%22%20d%3D%22M287%2069.4a17.6%2017.6%200%200%200-13-5.4H18.4c-5%200-9.3%201.8-12.9%205.4A17.6%2017.6%200%200%200%200%2082.2c0%205%201.8%209.3%205.4%2012.9l128%20127.9c3.6%203.6%207.8%205.4%2012.8%205.4s9.2-1.8%2012.8-5.4L287%2095c3.5-3.5%205.4-7.8%205.4-12.8%200-5-1.9-9.2-5.5-12.8z%22%2F%3E%3C%2Fsvg%3E")', backgroundRepeat: 'no-repeat', backgroundPosition: 'right center', backgroundSize: '0.8rem' },
  summaryBiasContainer: { display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', padding: '30px 0' },
  summaryBiasLabel: { fontSize: '0.85rem', fontWeight: '600', letterSpacing: '1px', color: '#D4D4D8', marginBottom: '8px' },
  summaryBiasValue: { fontSize: '2.6rem', fontWeight: '900', letterSpacing: '-0.025em', textTransform: 'uppercase', textAlign: 'center' },
  pillarBox: { backgroundColor: '#18181B', borderRadius: '8px', padding: '20px', display: 'flex', flexDirection: 'column', gap: '16px' },
  pillarRow: { display: 'flex', justifyContent: 'space-between', alignItems: 'center' },
  pillarName: { fontSize: '1rem', fontWeight: '500', color: '#E4E4E7' },
  pillarScore: { fontSize: '1.125rem', fontWeight: '700' },
  chartSection: { maxWidth: '1400px', margin: '0 auto 40px', backgroundColor: '#111111', borderRadius: '8px', padding: '25px', border: '1px solid #222222' },
  chartHeader: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', borderBottom: '2px solid #2563EB', paddingBottom: '15px', marginBottom: '15px' },
  trackingNote: { fontSize: '0.8rem', color: '#888888' },
  chartWrapper: { height: '350px', width: '100%', marginTop: '20px' },
  emptyChart: { color: '#888888', textAlign: 'center', padding: '48px 20px', fontSize: '0.92rem' },
  tooltip: { backgroundColor: '#000000', padding: '15px', border: '1px solid #222222', borderRadius: '6px', boxShadow: '0 4px 12px rgba(0,0,0,0.5)' },
  tooltipLabel: { margin: '0 0 8px 0', color: '#888888', fontSize: '0.9rem', borderBottom: '1px solid #222222', paddingBottom: '4px' },
  grid: { display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(420px, 1fr))', gap: '25px', maxWidth: '1400px', margin: '0 auto' },
  card: { backgroundColor: '#111111', borderRadius: '8px', padding: '25px', border: '1px solid #222222' },
  cardHeader: { display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '2px solid #2563EB', paddingBottom: '14px', marginBottom: '16px', gap: '12px' },
  cardTitle: { margin: 0, fontSize: '1.15rem', color: '#FFFFFF', letterSpacing: '1px' },
  spreadSub: { fontSize: '0.8rem', color: '#888888', marginTop: '6px' },
  catScoreBadge: { fontSize: '1.2rem', fontWeight: 'bold', backgroundColor: 'rgba(255,255,255,0.05)', padding: '5px 12px', borderRadius: '4px', flexShrink: 0 },
  compareColumns: { display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '14px' },
  col: { display: 'flex', flexDirection: 'column', gap: '8px' },
  colHeader: { fontSize: '0.78rem', fontWeight: '700', color: '#2563EB', letterSpacing: '1px', textTransform: 'uppercase', paddingBottom: '4px', borderBottom: '1px solid #1E1E24' },
  miniRow: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', backgroundColor: '#000000', padding: '8px 10px', borderRadius: '5px', border: '1px solid #1A1A1A', gap: '8px' },
  miniName: { color: '#CCCCCC', fontSize: '0.8rem', lineHeight: '1.2' },
  miniScore: { fontWeight: '700', fontSize: '0.88rem', flexShrink: 0 },
  metricList: { display: 'flex', flexDirection: 'column', gap: '12px' },
  metricRow: { display: 'flex', justifyContent: 'space-between', alignItems: 'center', backgroundColor: '#000000', padding: '12px 15px', borderRadius: '6px', fontSize: '0.9rem', border: '1px solid #1A1A1A' },
  metricName: { color: '#CCCCCC', fontWeight: '500' },
  metricScore: { fontWeight: 'bold', fontSize: '1.1rem', minWidth: '30px', textAlign: 'right' }
}