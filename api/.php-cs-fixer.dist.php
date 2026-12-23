<?php

// Boilerplate Symfony du pôle Code : règles @Symfony, sans exception.

$finder = (new PhpCsFixer\Finder())
    ->in(__DIR__)
    ->exclude(['var', 'vendor', 'node_modules'])
    // Fichier généré par Symfony (référence de configuration), pas du code à formater.
    ->notPath('config/reference.php')
;

return (new PhpCsFixer\Config())
    ->setRules([
        '@Symfony' => true,
    ])
    ->setFinder($finder)
    ->setCacheFile(__DIR__.'/var/.php-cs-fixer.cache')
    // À décommenter seulement si PHP-CS-Fixer refuse la version de PHP du projet (trop récente pour lui).
    // ->setUnsupportedPhpVersionAllowed(true)
;
