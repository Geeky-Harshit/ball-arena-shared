import { createFileRoute } from '@tanstack/react-router'
import { HomeScreen } from '#/features/home/HomeScreen'
import { AppIdentity } from '#/generated/app'
import { strings } from '#/generated/strings'

export const Route = createFileRoute('/')({
  head: () => ({ meta: [{ title: `${strings.homeArenaTitle} · ${AppIdentity.name}` }] }),
  component: HomeScreen,
})
