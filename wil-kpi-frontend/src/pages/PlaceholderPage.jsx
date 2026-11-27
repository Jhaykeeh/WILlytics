export default function PlaceholderPage({ title, description }) {
  return (
    <section className="page">
      <div className="page-heading">
        <div>
          <p className="eyebrow">Module preview</p>
          <h1>{title}</h1>
          <p className="muted">{description}</p>
        </div>
      </div>
      <div className="placeholder">
        <h2>Not available yet</h2>
        <p>This screen is ready for the matching backend module.</p>
      </div>
    </section>
  )
}
