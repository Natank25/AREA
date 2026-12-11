/*
** EPITECH PROJECT, 2026
** Area
** File description:
** App
*/

import { Button } from '@/components/ui/button'

export default function App() {
  return (
    <main className="p-8">
      <h1 className="mb-4 text-2xl font-bold">AREA</h1>
      <Button>Sign in</Button>
      <p className="mt-4 text-success">Run succeeded</p>
      <p className="text-warning">Connection expires soon</p>
      <p className="text-destructive">Run failed</p>
    </main>
  )
}
