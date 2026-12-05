import { useEffect, useState } from 'react'
import { ReactFlow } from '@xyflow/react'
import '@xyflow/react/dist/style.css'

const nodes = [
  { id: 'trigger', position: { x: 0, y: 0 }, data: { label: 'Trigger: new mail' } },
  { id: 'condition', position: { x: 0, y: 100 }, data: { label: 'Condition: unread > 10' } },
  { id: 'reaction', position: { x: 0, y: 200 }, data: { label: 'Reaction: send DM' } },
]
const edges = [
  { id: 'e1', source: 'trigger', target: 'condition' },
  { id: 'e2', source: 'condition', target: 'reaction' },
]

export default function App() {
  const [status, setStatus] = useState('...')
  useEffect(() => {
    fetch('/ping').then((r) => r.json()).then((d) => setStatus(d.status))
  }, [])
  return (
    <>
      <p>ping: {status}</p>
      <div style={{ width: 400, height: 400 }}>
        <ReactFlow nodes={nodes} edges={edges} />
      </div>
    </>
  )
}
