<?php

declare(strict_types=1);

namespace App\Repository;

use App\Entity\InstallReport;
use Doctrine\Bundle\DoctrineBundle\Repository\ServiceEntityRepository;
use Doctrine\Persistence\ManagerRegistry;

/**
 * @extends ServiceEntityRepository<InstallReport>
 */
class InstallReportRepository extends ServiceEntityRepository
{
    public function __construct(ManagerRegistry $registry)
    {
        parent::__construct($registry, InstallReport::class);
    }

    /** Le même échec a-t-il déjà été signalé pour cette version de l'app ? */
    public function isKnown(string $packageName, string $appVersion, string $error): bool
    {
        return $this->count(['packageName' => $packageName, 'appVersion' => $appVersion, 'error' => $error]) > 0;
    }

    public function purgeBefore(\DateTimeImmutable $limit): void
    {
        $this->getEntityManager()->createQuery('DELETE FROM App\Entity\InstallReport r WHERE r.createdAt < :limit')
            ->execute(['limit' => $limit]);
    }
}
