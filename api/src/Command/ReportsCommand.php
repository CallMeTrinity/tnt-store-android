<?php

declare(strict_types=1);

namespace App\Command;

use App\Entity\InstallReport;
use App\Repository\InstallReportRepository;
use Symfony\Component\Console\Attribute\AsCommand;
use Symfony\Component\Console\Attribute\Option;
use Symfony\Component\Console\Command\Command;
use Symfony\Component\Console\Formatter\OutputFormatter;
use Symfony\Component\Console\Style\SymfonyStyle;

#[AsCommand('app:reports', 'Liste les derniers échecs d\'installation signalés')]
final readonly class ReportsCommand
{
    public function __construct(private InstallReportRepository $reports)
    {
    }

    public function __invoke(SymfonyStyle $io, #[Option('Nombre de signalements affichés')] int $limit = 30): int
    {
        $reports = $this->reports->findBy([], ['createdAt' => 'DESC'], $limit);
        if ([] === $reports) {
            $io->success('Aucun signalement.');

            return Command::SUCCESS;
        }

        $io->table(
            ['Date', 'Application', 'Version', 'Erreur', 'Détail', 'Téléphone', 'Android', 'Store'],
            array_map(static fn (InstallReport $report) => array_map(self::clean(...), [
                $report->getCreatedAt()->format('d/m/Y H:i'),
                $report->getPackageName(),
                $report->getAppVersion(),
                $report->getError(),
                $report->getDetail() ?? '',
                $report->getDeviceModel(),
                'API '.$report->getAndroidApi(),
                $report->getStoreVersion(),
            ]), $reports),
        );

        return Command::SUCCESS;
    }

    /** Ces textes viennent d'inconnus : pas de séquences de contrôle dans le terminal. */
    private static function clean(string $text): string
    {
        return OutputFormatter::escape((string) preg_replace('/[\p{C}]+/u', ' ', $text));
    }
}
