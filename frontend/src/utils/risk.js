/** Maps a 0 to 100 risk score to a level: high 70+, medium 40 to 69, low below 40. */
export function riskLevel(score) {
  if (score >= 70) return 'high'
  if (score >= 40) return 'medium'
  return 'low'
}
