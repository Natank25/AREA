/*
** EPITECH PROJECT, 2026
** Area
** File description:
** WorkflowDemo
*/

import { Clock, FileText, GitBranch, Mail, MessageSquare } from 'lucide-react'
import { BranchLines, Connector, WorkflowNode } from '@/components/WorkflowNode'

export default function WorkflowDemo() {
	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="text-2xl font-bold">Mail digest</h1>
			<p className="mb-6 text-muted-foreground">Demo workflow. Nothing is saved.</p>

			<div className="flex flex-col items-center">
				<WorkflowNode
					kind="Action"
					title="Timer"
					detail="Every day at 08:00"
					icon={Clock}
				/>
				<Connector />
				<WorkflowNode
					kind="Reaction"
					title="Fetch unread mails"
					detail="Service: Google"
					icon={Mail}
				/>
				<Connector />
				<WorkflowNode
					kind="Condition"
					title="More than 5 unread mails?"
					detail="Reads {{ node_2.unread_count }}"
					icon={GitBranch}
				/>
				<Connector />

				<div className="grid w-full grid-cols-1 gap-y-6 sm:grid-cols-2">
					<section aria-labelledby="branch-yes" className="relative flex flex-col items-center px-3 sm:pt-6">
						<BranchLines side="left" />
						<h2 id="branch-yes" className="mb-2 text-sm font-medium">Yes</h2>
						<WorkflowNode
							kind="Reaction"
							title="Send a message"
							detail="Service: Discord"
							icon={MessageSquare}
						/>
					</section>
					<section aria-labelledby="branch-no" className="relative flex flex-col items-center px-3 sm:pt-6">
						<BranchLines side="right" />
						<h2 id="branch-no" className="mb-2 text-sm font-medium">No</h2>
						<WorkflowNode
							kind="Reaction"
							title="Create a page"
							detail="Service: Notion"
							icon={FileText}
						/>
					</section>
				</div>
			</div>
		</main>
	)
}
