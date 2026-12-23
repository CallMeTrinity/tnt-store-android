<?php

declare(strict_types=1);

namespace App\Controller;

use App\Dto\ReportRequest;
use App\Entity\InstallReport;
use App\Repository\InstallReportRepository;
use App\Security\RateLimit;
use Doctrine\ORM\EntityManagerInterface;
use Psr\Clock\ClockInterface;
use Psr\Log\LoggerInterface;
use Symfony\Bridge\Twig\Mime\TemplatedEmail;
use Symfony\Component\DependencyInjection\Attribute\Autowire;
use Symfony\Component\HttpFoundation\Request;
use Symfony\Component\HttpFoundation\Response;
use Symfony\Component\HttpKernel\Attribute\MapRequestPayload;
use Symfony\Component\Mailer\Exception\TransportExceptionInterface;
use Symfony\Component\Mailer\MailerInterface;
use Symfony\Component\Mime\Address;
use Symfony\Component\RateLimiter\RateLimiterFactoryInterface;
use Symfony\Component\Routing\Attribute\Route;

final readonly class ReportController
{
    private const string RETENTION = '180 days';

    public function __construct(
        private InstallReportRepository $reports,
        private EntityManagerInterface $entityManager,
        private MailerInterface $mailer,
        private LoggerInterface $logger,
        private RateLimiterFactoryInterface $reportPerIpLimiter,
        private RateLimiterFactoryInterface $reportGlobalLimiter,
        private RateLimiterFactoryInterface $reportEmailLimiter,
        #[Autowire('%env(MAILER_FROM)%')]
        private string $owner,
    ) {
    }

    #[Route('/v1/reports', methods: ['POST'], format: 'json')]
    public function __invoke(
        #[MapRequestPayload] ReportRequest $payload,
        Request $request,
        ClockInterface $clock,
    ): Response {
        RateLimit::enforce($this->reportPerIpLimiter, $request->getClientIp());
        RateLimit::enforce($this->reportGlobalLimiter, 'all');

        $now = $clock->now();
        $this->reports->purgeBefore($now->modify('-'.self::RETENTION));
        $isNew = !$this->reports->isKnown($payload->packageName, $payload->appVersion, $payload->error);

        $report = new InstallReport($payload, $now);
        $this->entityManager->persist($report);
        $this->entityManager->flush();

        // Un email au premier signalement d'un problème, pas à chaque répétition.
        if ($isNew && $this->reportEmailLimiter->create('all')->consume()->isAccepted()) {
            $this->notifyOwner($report);
        }

        return new Response(status: Response::HTTP_NO_CONTENT);
    }

    private function notifyOwner(InstallReport $report): void
    {
        try {
            $this->mailer->send(
                (new TemplatedEmail())
                    ->from(new Address($this->owner, 'TNT Store'))
                    ->to($this->owner)
                    ->subject(\sprintf('Échec d\'installation : %s %s', $report->getPackageName(), $report->getAppVersion()))
                    // Texte seul : le contenu vient d'un inconnu.
                    ->textTemplate('email/install_report.txt.twig')
                    ->context(['report' => $report]),
            );
        } catch (TransportExceptionInterface $e) {
            // Le signalement est enregistré, c'est l'essentiel.
            $this->logger->error('Signalement enregistré, mais email non envoyé.', ['exception' => $e]);
        }
    }
}
